# -*- coding: utf-8 -*-
"""小德社区 - 小德币双向兑换专用接口（内部调用）"""
import os
from fastapi import APIRouter, Depends, HTTPException, Header
from sqlalchemy.orm import Session
from ..database import get_db
from ..models import User, BalanceLog
from ..deps import get_current_user

router = APIRouter(prefix="/api/coins", tags=["金币兑换"])

# 内部共享密钥（只允许小德币服务调用）
import os as _os_ik
# SEC_INTERNAL_KEY: 从环境变量读取，不再硬编码
INTERNAL_KEY = (_os_ik.environ.get("XIAODE_INTERNAL_KEY") or "").strip()


def _cents(user: User) -> int:
    c = getattr(user, "balance_cents", None)
    if not c:
        c = (user.balance or 0) * 100
    return int(c or 0)


def _apply(db: Session, user: User, delta_cents: int, kind: str, detail: str):
    before = _cents(user)
    after = before + int(delta_cents)
    if after < 0:
        after = 0
    user.balance_cents = after
    user.balance = after / 100.0
    db.add(BalanceLog(
        user_id=user.id, delta=int(delta_cents), kind=kind, detail=detail,
        moment_id=0, balance_after=after,
    ))
    return before, after


@router.post("/exchange-credit", summary="小德币兑换为金币（给小德币服务内部调用）")
def exchange_credit(data: dict, x_internal_key: str = Header(default="", alias="X-Internal-Key"),
                    db: Session = Depends(get_db)):
    if x_internal_key != INTERNAL_KEY:
        raise HTTPException(status_code=403, detail="无权调用")
    uid = int(data.get("uid") or 0)
    amount = float(data.get("amount") or 0)
    ex_id = int(data.get("exchange_id") or 0)
    note = str(data.get("note") or "")
    if uid <= 0 or amount <= 0:
        raise HTTPException(status_code=400, detail="参数不合法")

    user = db.query(User).filter(User.id == uid).first()
    if not user:
        raise HTTPException(status_code=404, detail="社区用户不存在")
    if getattr(user, "is_banned", 0):
        raise HTTPException(status_code=403, detail="社区账号已被封禁")

    # 幂等：同一 exchange_id 已处理过就直接返回
    tag = "小德币兑换#%d" % ex_id
    done = db.query(BalanceLog).filter(
        BalanceLog.user_id == uid, BalanceLog.kind == "exchange_in",
        BalanceLog.detail.like("小德币兑换#%d%%" % ex_id)
    ).first()
    if done:
        return {"ok": True, "duplicated": True, "balance": _cents(user) / 100.0}

    delta = int(round(amount * 100))
    before, after = _apply(db, user, delta, "exchange_in", tag + " +%.2f 金币" % amount)
    db.commit()
    return {"ok": True, "uid": uid, "before": before / 100.0,
            "after": after / 100.0, "amount": amount}


@router.post("/exchange-debit", summary="金币兑换为小德币（扣社区金币，内部调用）")
def exchange_debit(data: dict, x_internal_key: str = Header(default="", alias="X-Internal-Key"),
                   db: Session = Depends(get_db)):
    if x_internal_key != INTERNAL_KEY:
        raise HTTPException(status_code=403, detail="无权调用")
    uid = int(data.get("uid") or 0)
    amount = float(data.get("amount") or 0)
    ex_id = int(data.get("exchange_id") or 0)
    if uid <= 0 or amount <= 0:
        raise HTTPException(status_code=400, detail="参数不合法")

    user = db.query(User).filter(User.id == uid).first()
    if not user:
        raise HTTPException(status_code=404, detail="社区用户不存在")
    if getattr(user, "is_banned", 0):
        raise HTTPException(status_code=403, detail="社区账号已被封禁")

    done = db.query(BalanceLog).filter(
        BalanceLog.user_id == uid, BalanceLog.kind == "exchange_out",
        BalanceLog.detail.like("小德币兑换#%d%%" % ex_id)
    ).first()
    if done:
        return {"ok": True, "duplicated": True, "balance": _cents(user) / 100.0}

    delta = -int(round(amount * 100))
    if _cents(user) + delta < 0:
        raise HTTPException(status_code=400, detail="社区金币不足")

    tag = "小德币兑换#%d" % ex_id
    before, after = _apply(db, user, delta, "exchange_out", tag + " -%.2f 金币" % amount)
    db.commit()
    return {"ok": True, "uid": uid, "before": before / 100.0,
            "after": after / 100.0, "amount": amount}


@router.get("/balance/{uid}", summary="查询社区金币余额（内部调用）")
def balance_of(uid: int, x_internal_key: str = Header(default="", alias="X-Internal-Key"),
               db: Session = Depends(get_db)):
    if x_internal_key != INTERNAL_KEY:
        raise HTTPException(status_code=403, detail="无权调用")
    user = db.query(User).filter(User.id == uid).first()
    if not user:
        raise HTTPException(status_code=404, detail="社区用户不存在")
    return {"ok": True, "uid": uid, "balance": _cents(user) / 100.0,
            "username": user.username, "nickname": user.nickname or ""}

# ============ WALLET_AGG_V1: 我的钱包（小德币 + 金币） ============
BANK_BASE = "http://127.0.0.1:3000"
BANK_WEB = "https://bank.example.com"


def _bank_lookup(cuid: int) -> dict:
    """查小德银行：是否绑定 + XD 余额。失败时返回未绑定。"""
    try:
        import httpx
        with httpx.Client(timeout=3.0) as cli:
            r = cli.get(
                BANK_BASE + "/api/internal/community-lookup/%d" % cuid,
                headers={"X-Internal-Key": INTERNAL_KEY},
            )
            if r.status_code == 200:
                return r.json()
    except Exception:
        pass
    return {"bound": False, "username": "", "xd_balance": 0.0, "nickname": ""}


@router.get("/wallet", summary="我的钱包：小德币 + 金币")
def my_wallet(db: Session = Depends(get_db), current: User = Depends(get_current_user)):
    """WALLET_AGG_V1

    返回：
    - coin: 金币（社区本地）
    - xd:   小德币（小德银行，实时查询）
    """
    cents = _cents(current)
    bk = _bank_lookup(current.id)

    return {
        "coin": {
            "balance_cents": cents,
            "balance": round(cents / 100.0, 2),
            "coin_per_yuan": 10,
        },
        "xd": {
            "bound": bool(bk.get("bound")),
            "balance": float(bk.get("xd_balance") or 0),
            "bank_username": bk.get("username") or "",
            "rate_to_coin": 10.0,
            "bank_bind_url": BANK_WEB + "/me?cuid=%d" % current.id,
            "bank_home_url": BANK_WEB,
        },
        "uid": current.uid or "",
    }

# ═══════════════════════════════════════════════════════════════
# SWAP_V1: 用户自助互换 金币 <-> 小德币
# 比例：1 XD = 1 元 = 10 金币（即 1 金币 = 0.1 元 = 0.1 XD）
# ═══════════════════════════════════════════════════════════════

COIN_PER_XD_FALLBACK = 10.0   # 银行不可用时的兜底汇率
BANK_BASE = "http://127.0.0.1:3000"


def _load_bank_key() -> str:
    """读取银行内部密钥
    优先环境变量，其次直接读 /opt/bank/.env，
    保证社区端与银行端用的是同一个 key。
    """
    k = os.environ.get("XD_INTERNAL_KEY", "").strip()
    if k:
        return k
    for path in ("/opt/bank/.env", "/opt/bank/.env.local"):
        try:
            with open(path, "r", encoding="utf-8") as f:
                for line in f:
                    line = line.strip()
                    if line.startswith("XD_INTERNAL_KEY="):
                        return line.split("=", 1)[1].strip().strip('"').strip("'")
        except Exception:
            continue
    return ""


BANK_KEY = _load_bank_key()


def _get_live_rate() -> dict:
    """实时从银行获取汇率（SWAP_RATE_V2）

    返回 {rate, base_rate, rate_text, ok}
    银行不可用时降级到 fallback，保证功能不中断。
    """
    import json as _json
    import urllib.request as _req
    try:
        url = BANK_BASE + "/api/internal/coin-rate"
        r = _req.Request(url)
        if BANK_KEY:
            r.add_header("X-Internal-Key", BANK_KEY)
        with _req.urlopen(r, timeout=4) as resp:
            d = _json.loads(resp.read().decode())
        if d.get("ok") and d.get("rate"):
            rate = float(d["rate"])
            if rate > 0:
                return {
                    "ok": True,
                    "rate": rate,
                    "base_rate": float(d.get("base_rate") or rate),
                    "rate_text": d.get("rate_text") or ("1 小德币 ≈ %.2f 金币" % rate),
                }
    except Exception:
        pass
    return {
        "ok": False,
        "rate": COIN_PER_XD_FALLBACK,
        "base_rate": COIN_PER_XD_FALLBACK,
        "rate_text": "1 小德币 ≈ %.2f 金币（离线）" % COIN_PER_XD_FALLBACK,
    }
BANK_API = "http://127.0.0.1:3000"   # 银行内部地址


def _bank_post(path, payload):
    """调用银行内部接口"""
    import urllib.request as _ur
    import json as _j
    body = _j.dumps(payload).encode()
    req = _ur.Request(BANK_API + path, data=body, method="POST")
    req.add_header("Content-Type", "application/json")
    req.add_header("X-Internal-Key", INTERNAL_KEY)
    with _ur.urlopen(req, timeout=15) as resp:
        return _j.loads(resp.read().decode())


@router.get("/swap-info", summary="互换信息：余额和实时汇率")
def swap_info(db: Session = Depends(get_db),
              current: User = Depends(get_current_user)):
    """SWAP_RATE_V3: 汇率实时从银行获取，不再写死"""
    cents = _cents(current)
    bk = _bank_lookup(current.id)
    rt = _get_live_rate()
    return {
        "coin_cents": cents,
        "coin_balance": round(cents / 100.0, 2),
        "xd_balance": float(bk.get("xd_balance") or 0),
        "xd_bound": bool(bk.get("bound")),
        "coin_per_xd": rt["rate"],
        "base_rate": rt["base_rate"],
        "rate_online": rt["ok"],
        "rate_text": rt["rate_text"],
    }


@router.post("/swap", summary="金币 <-> 小德币 互换")
def swap(data: dict, db: Session = Depends(get_db),
         current: User = Depends(get_current_user)):
    """
    SWAP_V1
    body: {"direction": "coin2xd" | "xd2coin", "amount": 数量}
      - coin2xd: amount = 要花掉的金币数（整数，必须是 10 的倍数）
      - xd2coin: amount = 要换成的金币数（整数，必须是 10 的倍数）
    """
    direction = str(data.get("direction") or "").strip()
    try:
        amount_coin = int(data.get("amount") or 0)
    except Exception:
        raise HTTPException(status_code=400, detail="数量不合法")

    if direction not in ("coin2xd", "xd2coin"):
        raise HTTPException(status_code=400, detail="方向不合法")
    if amount_coin <= 0:
        raise HTTPException(status_code=400, detail="数量必须大于 0")
    # 检查银行绑定
    bk = _bank_lookup(current.id)
    if not bk.get("bound"):
        raise HTTPException(status_code=400, detail="请先绑定小德银行账户")
    # SWAP_RATE_V3: 实时汇率（银行端维护，会不断刷新）
    rt = _get_live_rate()
    rate = rt["rate"]
    if rate <= 0:
        raise HTTPException(status_code=502, detail="汇率异常，请稍后再试")
    # 不再要求整数倍，任意金额都可以
    cents = int(amount_coin * 100)
    if direction == "coin2xd":
        xd_amount = round(amount_coin / rate, 2)
    else:
        xd_amount = round(amount_coin / rate, 4)

    # ───── 金币 → 小德币 ─────
    if direction == "coin2xd":
        have = _cents(current)
        if have < cents:
            raise HTTPException(
                status_code=400,
                detail="金币不足，当前 %.2f 金币，需要 %d 金币" % (have / 100.0, amount_coin))

        # 先扣社区金币
        before, after = _apply(db, current, -cents, "swap_out",
                               "换小德币 -%d 金币" % amount_coin)
        db.commit()

        # 再通知银行加币
        try:
            r = _bank_post("/api/internal/credit", {
                "uid": current.id,
                "amount": xd_amount,
                "note": "社区金币兑换 +%.2f XD" % xd_amount,
            })
            if not r.get("ok"):
                raise RuntimeError(str(r))
        except Exception as e:
            # 银行失败 → 回滚社区金币
            _apply(db, current, cents, "swap_rollback",
                   "兑换失败回滚 +%d 金币" % amount_coin)
            db.commit()
            raise HTTPException(status_code=502, detail="银行服务异常，已回滚：%s" % e)

        return {
            "ok": True,
            "direction": direction,
            "coin_change": -amount_coin,
            "xd_change": xd_amount,
            "coin_balance": round(after / 100.0, 2),
            "msg": "成功兑换 %.2f 小德币" % xd_amount,
        }

    # ───── 小德币 → 金币 ─────
    xd_have = float(bk.get("xd_balance") or 0)
    if xd_have < xd_amount:
        raise HTTPException(
            status_code=400,
            detail="小德币不足，当前 %.2f XD，需要 %.2f XD" % (xd_have, xd_amount))

    # 先扣银行币
    try:
        r = _bank_post("/api/internal/debit", {
            "uid": current.id,
            "amount": xd_amount,
            "note": "兑换社区金币 -%.2f XD" % xd_amount,
        })
        if not r.get("ok"):
            raise RuntimeError(str(r))
    except Exception as e:
        raise HTTPException(status_code=502, detail="银行扣款失败：%s" % e)

    # 再加社区金币
    before, after = _apply(db, current, cents, "swap_in",
                           "换金币 +%d 金币" % amount_coin)
    db.commit()

    return {
        "ok": True,
        "direction": direction,
        "coin_change": amount_coin,
        "xd_change": -xd_amount,
        "coin_balance": round(after / 100.0, 2),
        "msg": "成功兑换 %d 金币" % amount_coin,
    }
