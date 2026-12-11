-- 小德日历 API v3 迁移：日记支持图片(最多5张)与视频(最大10MB)
-- 给 diaries 表新增 images、video 两列
ALTER TABLE diaries ADD COLUMN images TEXT NOT NULL DEFAULT '';
ALTER TABLE diaries ADD COLUMN video TEXT NOT NULL DEFAULT '';
