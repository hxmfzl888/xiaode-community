# -*- coding: utf-8 -*-
"""小德日历 API - 数据库迁移执行器（v1 -> v2）

用法：
    cd /root/xiaode-api
    python3 sql/run_migrate.py

特点：
    - 自动备份原库为 xiaode.db.bak.<时间戳>
    - ALTER TABLE 若列已存在会自动跳过，可反复执行
    - 最后打印全部表结构，方便核对
"""
import os
import sqlite3
import sys
import time

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DB = os.path.join(BASE, "xiaode.db")
SQL = os.path.join(BASE, "sql", "migrate_v2.sql")


def split_sql(text):
    """按分号切分 SQL，同时去掉纯注释行。"""
    stmts = []
    for raw in text.split(";"):
        lines = [l for l in raw.splitlines() if not l.strip().startswith("--")]
        s = "\n".join(lines).strip()
        if s:
            stmts.append(s)
    return stmts


def main():
    if not os.path.exists(DB):
        print("[!] 找不到数据库：%s" % DB)
        return 1
    if not os.path.exists(SQL):
        print("[!] 找不到迁移脚本：%s" % SQL)
        return 1

    bak = "%s.bak.%d" % (DB, int(time.time()))
    with open(DB, "rb") as f, open(bak, "wb") as g:
        g.write(f.read())
    print("[OK] 已备份数据库 -> %s" % os.path.basename(bak))

    conn = sqlite3.connect(DB)
    sql_text = open(SQL, encoding="utf-8").read()
    for stmt in split_sql(sql_text):
        head = stmt.split("(")[0].strip().replace("\n", " ")[:70]
        try:
            conn.execute(stmt)
            print("[OK]   %s" % head)
        except Exception as e:  # 列已存在等，忽略
            print("[SKIP] %s  <- %s" % (head, e))
    conn.commit()

    print("\n===== 当前表结构 =====")
    tables = sorted(r[0] for r in conn.execute(
        "SELECT name FROM sqlite_master WHERE type='table'"))
    for t in tables:
        cols = [r[1] for r in conn.execute("PRAGMA table_info(%s)" % t)]
        print("  %-15s %s" % (t, ", ".join(cols)))

    conn.close()
    print("\n[完成] 数据库迁移结束")
    return 0


if __name__ == "__main__":
    sys.exit(main())