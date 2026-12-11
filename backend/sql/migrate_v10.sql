-- v10: 消息撤回
ALTER TABLE chat_messages ADD COLUMN is_recalled BOOLEAN NOT NULL DEFAULT 0;
