-- v6: 点赞（动态/评论）+ 消息通知
CREATE TABLE IF NOT EXISTS moment_likes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    moment_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    created_at DATETIME,
    CONSTRAINT uq_moment_like UNIQUE (moment_id, user_id)
);
CREATE INDEX IF NOT EXISTS ix_moment_likes_moment_id ON moment_likes (moment_id);
CREATE INDEX IF NOT EXISTS ix_moment_likes_user_id ON moment_likes (user_id);

CREATE TABLE IF NOT EXISTS comment_likes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    comment_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    created_at DATETIME,
    CONSTRAINT uq_comment_like UNIQUE (comment_id, user_id)
);
CREATE INDEX IF NOT EXISTS ix_comment_likes_comment_id ON comment_likes (comment_id);
CREATE INDEX IF NOT EXISTS ix_comment_likes_user_id ON comment_likes (user_id);

CREATE TABLE IF NOT EXISTS notifications (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    actor_id INTEGER NOT NULL,
    type VARCHAR(20) NOT NULL,
    moment_id INTEGER,
    comment_id INTEGER,
    content VARCHAR(255) NOT NULL DEFAULT '',
    is_read BOOLEAN NOT NULL DEFAULT 0,
    created_at DATETIME
);
CREATE INDEX IF NOT EXISTS ix_notifications_user_id ON notifications (user_id);
CREATE INDEX IF NOT EXISTS ix_notifications_is_read ON notifications (is_read);
