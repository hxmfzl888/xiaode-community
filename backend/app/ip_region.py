# -*- coding: utf-8 -*-
"""
IP_REGION_V1: IP 归属地（省/直辖市）识别模块

设计要点：
  - 离线 ip2region 库，content buffer 全量加载（11MB，内存换速度）
  - 输出粒度：省份，如「湖南」「河南」「北京」
  - 境外统一「海外」，查不到统一「未知」
  - 结果做 LRU 缓存，避免同一 IP 反复查库
"""
import os
import threading
from collections import OrderedDict

_DB_PATH = "/opt/xiaode-api/data/ipdb/ip2region_v4.xdb"

_searcher = None
_load_lock = threading.Lock()
_load_failed = False

# 简单 LRU：ip -> region
_CACHE = OrderedDict()
_CACHE_MAX = 4096
_cache_lock = threading.Lock()

# 省级行政区后缀，去掉后得到「湖南」「河南」
_SUFFIXES = ("维吾尔自治区", "壮族自治区", "回族自治区", "自治区",
             "特别行政区", "省", "市")

# 直辖市：直接返回城市名
_MUNICIPALITIES = {"北京市", "上海市", "天津市", "重庆市"}

UNKNOWN = "未知"
OVERSEAS = "海外"


def _load():
    """惰性加载 xdb（首次调用时才算进内存）"""
    global _searcher, _load_failed
    if _searcher is not None:
        return _searcher
    if _load_failed:
        return None
    with _load_lock:
        if _searcher is not None:
            return _searcher
        try:
            from ip2region.searcher import Searcher
            from ip2region import util

            if not os.path.exists(_DB_PATH):
                _load_failed = True
                return None

            with open(_DB_PATH, "rb") as f:
                buf = f.read()
            _searcher = Searcher(util.IPv4, None, None, buf)
        except Exception:
            _load_failed = True
            return None
    return _searcher


# ===== IP_ONLINE_V1: 离线库盲区兜底（在线查询 + 长期缓存）=====
import json as _json
import time as _time
import ipaddress as _ipaddress

_ONLINE_CACHE = {}          # ip -> (region, expire_ts)
_ONLINE_CACHE_MAX = 8192
_ONLINE_TTL = 90 * 86400    # 查询结果缓存 90 天（归属地极少变）
_ONLINE_TIMEOUT = 4.0       # 单个接口超时（秒）
_ONLINE_LOCK = threading.Lock()
_ONLINE_STATS = {"hit": 0, "call": 0, "fail": 0}


def _is_private(ip: str) -> bool:
    """内网 / 保留地址判定"""
    try:
        a = _ipaddress.ip_address(ip)
        return a.is_private or a.is_loopback or a.is_reserved or a.is_link_local
    except Exception:
        return True


def _norm_province(txt: str) -> str:
    """把在线接口返回的省份名规范化（湖南/湖南省/Hunan -> 湖南）"""
    t = (txt or "").strip()
    if not t:
        return ""
    EN_MAP = {
        "beijing": "北京", "tianjin": "天津", "hebei": "河北", "shanxi": "山西",
        "inner mongolia": "内蒙古", "neimenggu": "内蒙古", "liaoning": "辽宁",
        "jilin": "吉林", "heilongjiang": "黑龙江", "shanghai": "上海",
        "jiangsu": "江苏", "zhejiang": "浙江", "anhui": "安徽", "fujian": "福建",
        "jiangxi": "江西", "shandong": "山东", "henan": "河南", "hubei": "湖北",
        "hunan": "湖南", "guangdong": "广东", "guangxi": "广西", "hainan": "海南",
        "chongqing": "重庆", "sichuan": "四川", "guizhou": "贵州", "yunnan": "云南",
        "tibet": "西藏", "xizang": "西藏", "shaanxi": "陕西", "gansu": "甘肃",
        "qinghai": "青海", "ningxia": "宁夏", "xinjiang": "新疆",
        "hong kong": "中国香港", "macau": "中国澳门", "taiwan": "中国台湾",
    }
    low = t.lower()
    if low in EN_MAP:
        return EN_MAP[low]
    return _clean(t)


def _fetch_json(url: str, headers=None):
    """极简 HTTP GET（不依赖 requests）"""
    import urllib.request as _ureq
    h = {"User-Agent": "Mozilla/5.0 (compatible; XiaodeBot/1.0)",
         "Accept": "application/json, */*"}
    if headers:
        h.update(headers)
    req = _ureq.Request(url, headers=h)
    with _ureq.urlopen(req, timeout=_ONLINE_TIMEOUT) as r:
        raw = r.read()
    for enc in ("utf-8", "gbk", "latin-1"):
        try:
            return _json.loads(raw.decode(enc))
        except Exception:
            continue
    return None


def _online_lookup(ip: str) -> str:
    """在线查询归属地：ip-api.com 主，ipinfo.io 备。失败返回空串"""
    _ONLINE_STATS["call"] += 1

    # --- 主接口 ip-api.com（免费版仅 http，50 次/分钟）---
    try:
        u = ("http://ip-api.com/json/%s?lang=zh-CN"
             "&fields=status,country,regionName,city" % ip)
        j = _fetch_json(u)
        if j and j.get("status") == "success":
            c = (j.get("country") or "").strip()
            if c and c not in ("中国", "China", "CN"):
                return OVERSEAS
            reg = _norm_province(j.get("regionName") or "")
            if reg and reg != UNKNOWN:
                return reg
    except Exception:
        pass

    # --- 备接口 ipinfo.io ---
    try:
        j = _fetch_json("https://ipinfo.io/%s/json" % ip)
        if j:
            c = (j.get("country") or "").strip()
            if c and c not in ("CN", "China"):
                return OVERSEAS
            reg = _norm_province(j.get("region") or "")
            if reg and reg != UNKNOWN:
                return reg
    except Exception:
        pass

    _ONLINE_STATS["fail"] += 1
    return ""


def _online_cached(ip: str) -> str:
    """带缓存的在线查询；仅查得到结果时才缓存"""
    now = _time.time()
    with _ONLINE_LOCK:
        hit = _ONLINE_CACHE.get(ip)
        if hit and hit[1] > now:
            _ONLINE_STATS["hit"] += 1
            return hit[0]
    reg = _online_lookup(ip)
    if reg:
        with _ONLINE_LOCK:
            if len(_ONLINE_CACHE) >= _ONLINE_CACHE_MAX:
                # 简单清理：丢掉已过期的
                expired = [k for k, v in _ONLINE_CACHE.items() if v[1] <= now]
                for k in expired[:1024]:
                    _ONLINE_CACHE.pop(k, None)
                if len(_ONLINE_CACHE) >= _ONLINE_CACHE_MAX:
                    _ONLINE_CACHE.clear()
            _ONLINE_CACHE[ip] = (reg, now + _ONLINE_TTL)
    return reg


# HMT_V1: 港澳台统一加「中国」前缀
_HMT_MAP = {
    "香港": "中国香港", "香港特别行政区": "中国香港", "HONG KONG": "中国香港",
    "澳门": "中国澳门", "澳门特别行政区": "中国澳门", "MACAU": "中国澳门", "MACAO": "中国澳门",
    "台湾": "中国台湾", "台湾省": "中国台湾", "TAIWAN": "中国台湾",
}


def _clean(province: str) -> str:
    """把「湖南省」→「湖南」，「北京市」→「北京」，「香港」→「中国香港」"""
    p = (province or "").strip()
    if not p:
        return UNKNOWN
    # HMT_V1: 港澳台优先匹配
    key = p.upper()
    if key in _HMT_MAP:
        return _HMT_MAP[key]
    for _k, _v in _HMT_MAP.items():
        if p == _k or (len(_k) > 2 and p.startswith(_k)):
            return _v
    if p in _MUNICIPALITIES:
        return p[:-1] if p.endswith("市") else p
    for sfx in _SUFFIXES:
        if p.endswith(sfx):
            return p[: -len(sfx)] or p
    return p


def ip_to_region(ip: str) -> str:
    """
    IP -> 归属地省份（如「湖南」）
    返回「未知」表示无法识别；「海外」表示境外。
    """
    if not ip:
        return UNKNOWN

    ip = str(ip).strip()
    # 内网 / 回环
    if ip in ("unknown", "127.0.0.1", "::1", "localhost", "0.0.0.0"):
        return UNKNOWN
    if ip.startswith(("10.", "192.168.", "172.16.", "172.17.", "172.18.",
                      "172.19.", "172.2", "172.30.", "172.31.", "169.254.")):
        return UNKNOWN

    with _cache_lock:
        hit = _CACHE.get(ip)
        if hit is not None:
            _CACHE.move_to_end(ip)
            return hit

    s = _load()
    if s is None:
        return UNKNOWN

    result = UNKNOWN
    try:
        raw = s.search(ip)          # 形如 中国|湖南省|岳阳市|移动|CN
        parts = (raw or "").split("|")
        country = parts[0].strip() if len(parts) > 0 else ""
        province = parts[1].strip() if len(parts) > 1 else ""

        if country and country not in ("中国", "China", "CN", "0"):
            result = OVERSEAS
        elif province and province not in ("0", ""):
            result = _clean(province)
        else:
            result = UNKNOWN
    except Exception:
        result = UNKNOWN

    # IP_ONLINE_V1: 离线库查不到 -> 在线兜底（内网地址不查）
    if result == UNKNOWN and not _is_private(ip):
        try:
            online = _online_cached(ip)
            if online:
                result = online
        except Exception:
            pass

    with _cache_lock:
        _CACHE[ip] = result
        if len(_CACHE) > _CACHE_MAX:
            _CACHE.popitem(last=False)

    return result


def get_request_region(request) -> str:
    """从 FastAPI Request 直接取归属地"""
    try:
        from .sec_hardening import get_real_ip
        ip = get_real_ip(request)
        return ip_to_region(ip)
    except Exception:
        return UNKNOWN


def warmup():
    """启动时预热，避免首个请求卡顿"""
    _load()
    # 自查一下数据库是否可用
    return ip_to_region("114.114.114.114")