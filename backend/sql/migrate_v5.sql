-- v5: 评论支持回复（parent_id）
ALTER TABLE comments ADD COLUMN parent_id INTEGER;
