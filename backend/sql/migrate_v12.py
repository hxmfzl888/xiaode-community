# -*- coding: utf-8 -*-
"""v12 迁移：users 加 email/chat_theme/chat_bg；moments 加 videos；新建 email_codes"""
import os, sqlite3
BASE = os.path.dirname(os.path.abspath(__file__))
DB = os.path.join(os.path.dirname(BASE), "xiaode.db")
if not os.path.exists(DB):
    print("[ERR] db not found:", DB); raise SystemExit(1)
con = sqlite3.connect(DB); cur = con.cursor()
def cols(t):
    return [r[1] for r in cur.execute("PRAGMA table_info(%s)" % t).fetchall()]
def add(t, c, ddl):
    if c not in cols(t):
        cur.execute("ALTER TABLE %s ADD COLUMN %s %s" % (t, c, ddl)); print("[ADD]", t, c)
    else:
        print("[SKIP]", t, c)
add("users", "email", "VARCHAR(120) DEFAULT ''")
add("users", "chat_theme", "VARCHAR(30) DEFAULT ''")
add("users", "chat_bg", "VARCHAR(255) DEFAULT ''")
add("moments", "videos", "TEXT DEFAULT ''")
cur.execute("""CREATE TABLE IF NOT EXISTS email_codes (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  email VARCHAR(120) NOT NULL,
  code VARCHAR(10) NOT NULL,
  purpose VARCHAR(20) NOT NULL DEFAULT 'register',
  used BOOLEAN NOT NULL DEFAULT 0,
  created_at DATETIME
)""")
cur.execute("CREATE INDEX IF NOT EXISTS ix_email_codes_email ON email_codes(email)")
con.commit(); con.close()
print("[OK] migrate v12 done")
