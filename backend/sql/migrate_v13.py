# -*- coding: utf-8 -*-
"""小德助手 API - 数据库迁移 v13
新增：users.name_color（名字颜色）、users.text_effect（文字特效）
以及 moments/comments/chat_messages 无需改，特效随用户资料返回。
幂等：可重复执行。
"""
import sqlite3
import os

DB = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "xiaode.db")


def col_exists(cur, table, col):
    cur.execute("PRAGMA table_info(%s)" % table)
    return any(r[1] == col for r in cur.fetchall())


def main():
    c = sqlite3.connect(DB)
    cur = c.cursor()
    added = []
    if not col_exists(cur, "users", "name_color"):
        cur.execute("ALTER TABLE users ADD COLUMN name_color VARCHAR(20) NOT NULL DEFAULT ''")
        added.append("users.name_color")
    if not col_exists(cur, "users", "text_effect"):
        cur.execute("ALTER TABLE users ADD COLUMN text_effect VARCHAR(20) NOT NULL DEFAULT ''")
        added.append("users.text_effect")
    c.commit()
    c.close()
    print("migrate_v13 done, added:", added or "nothing")


if __name__ == "__main__":
    main()
