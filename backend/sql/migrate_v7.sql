-- v7: 好友 / 私聊消息 / 任务流水 + users 加等级字段
ALTER TABLE users ADD COLUMN exp INTEGER NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN level INTEGER NOT NULL DEFAULT 1;
ALTER TABLE users ADD COLUMN last_sign_date VARCHAR(10);

CREATE TABLE IF NOT EXISTS friendships (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    friend_id INTEGER NOT NULL,
    status VARCHAR(12) NOT NULL DEFAULT 'pending',
    created_at DATETIME,
    updated_at DATETIME,
    CONSTRAINT uq_friend_pair UNIQUE (user_id, friend_id)
);
CREATE INDEX IF NOT EXISTS ix_friendships_user_id ON friendships (user_id);
CREATE INDEX IF NOT EXISTS ix_friendships_friend_id ON friendships (friend_id);

CREATE TABLE IF NOT EXISTS chat_messages (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    sender_id INTEGER NOT NULL,
    receiver_id INTEGER NOT NULL,
    kind VARCHAR(10) NOT NULL DEFAULT 'text',
    content TEXT NOT NULL DEFAULT '',
    is_read BOOLEAN NOT NULL DEFAULT 0,
    created_at DATETIME
);
CREATE INDEX IF NOT EXISTS ix_chat_sender ON chat_messages (sender_id);
CREATE INDEX IF NOT EXISTS ix_chat_receiver ON chat_messages (receiver_id);

CREATE TABLE IF NOT EXISTS task_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    task_key VARCHAR(40) NOT NULL,
    exp INTEGER NOT NULL DEFAULT 0,
    created_at DATETIME
);
CREATE INDEX IF NOT EXISTS ix_task_logs_user ON task_logs (user_id);
CREATE INDEX IF NOT EXISTS ix_task_logs_key ON task_logs (task_key);
