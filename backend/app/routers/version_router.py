# -*- coding: utf-8 -*-
"""小德社区 - 版本管理：App 检查更新 + 后台配置"""
from typing import Optional
from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from ..database import get_db
from ..models import User, AppConfig
from ..deps import get_current_admin

router = APIRouter(prefix="/api/app", tags=["App版本"])

DEFAULTS = {
    "latest_version": "7.0.0",
    "min_version": "0.0.0",
    "force": "false",
    "download_url": "http://xiaode.example.com/",
    "changelog": "",
    "notice": "有新版本可用，建议更新体验最新功能。",
    # IOS_POPUP_V1: 仿 iOS 强制弹窗（后台可配置）
    "popup_enabled": "false",        # 总开关，false 则完全不弹
    "popup_title": "发现新版本",
    "popup_content": "",             # 留空则用 notice
    "popup_btn1_text": "立即更新",
    "popup_btn1_action": "update",   # update=跳浏览器 / exit=退出应用 / none=无响应
    "popup_btn1_url": "https://example.com/",
    "popup_btn2_text": "",           # 留空则不显示次按钮
    "popup_btn2_action": "exit",
    "popup_btn2_url": "",
    "popup_force_exit": "false",     # true=点空白区域也退出应用
}


def _get(db: Session, key: str) -> str:
    row = db.query(AppConfig).filter(AppConfig.key == key).first()
    return row.value if row and row.value is not None else DEFAULTS.get(key, "")


def _set(db: Session, key: str, value: str):
    row = db.query(AppConfig).filter(AppConfig.key == key).first()
    if row:
        row.value = value
    else:
        db.add(AppConfig(key=key, value=value))


@router.get("/version", summary="App 检查更新（公开）")
def app_version(db: Session = Depends(get_db)):
    latest = _get(db, "latest_version")
    minv = _get(db, "min_version")
    force = _get(db, "force").lower() in ("1", "true", "yes")
    _notice = _get(db, "notice")
    _content = _get(db, "popup_content") or _notice
    return {
        "latest_version": latest,
        "min_version": minv,
        "force": force,
        "download_url": _get(db, "download_url"),
        "changelog": _get(db, "changelog"),
        "notice": _notice,
        # IOS_POPUP_V1: 仿 iOS 弹窗配置
        "popup_enabled": _get(db, "popup_enabled").lower() in ("1", "true", "yes"),
        "popup_title": _get(db, "popup_title") or "发现新版本",
        "popup_content": _content,
        "popup_btn1_text": _get(db, "popup_btn1_text") or "立即更新",
        "popup_btn1_action": _get(db, "popup_btn1_action") or "update",
        "popup_btn1_url": _get(db, "popup_btn1_url") or _get(db, "download_url"),
        "popup_btn2_text": _get(db, "popup_btn2_text"),
        "popup_btn2_action": _get(db, "popup_btn2_action") or "exit",
        "popup_btn2_url": _get(db, "popup_btn2_url"),
        "popup_force_exit": _get(db, "popup_force_exit").lower() in ("1", "true", "yes"),
    }


@router.get("/version/admin", summary="读取版本配置（管理员）")
def version_admin_get(db: Session = Depends(get_db), admin: User = Depends(get_current_admin)):
    return {k: _get(db, k) for k in DEFAULTS.keys()}


@router.post("/version/admin", summary="保存版本配置（管理员）")
def version_admin_set(data: dict, db: Session = Depends(get_db),
                      admin: User = Depends(get_current_admin)):
    for k in DEFAULTS.keys():
        if k in data:
            _set(db, k, str(data[k]))
    db.commit()
    return {k: _get(db, k) for k in DEFAULTS.keys()}