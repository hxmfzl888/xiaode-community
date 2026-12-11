# -*- coding: utf-8 -*-
"""APP_IMG_COMPRESS_V1: 全站图片上传自动压缩

规则（用户确认）：
  - 超过 1MB 才压缩，<= 1MB 原样保存
  - 压缩质量起始 82，逐步降到 60
  - 若仍超限，缩到最长边 1280px
  - GIF 动图跳过压缩（避免掉帧）
  - 有透明通道保留 PNG，否则转 JPG
  - 背景图（/uploads/vipbg/）不压缩

用法：
    from app.img_compress import compress_image
    data, ext = compress_image(data, ext)
"""

import io

THRESHOLD = 1024 * 1024          # 1MB：超过才压缩
TARGET = 950 * 1024              # 压缩目标 950KB（留余量，确保 < 1MB）
MAX_SIDE = 1280                  # 最长边 1280px
START_QUALITY = 82               # 起始质量
MIN_QUALITY = 60                 # 最低质量
SKIP_EXTS = ("gif",)             # GIF 跳过


def _try_import():
    try:
        from PIL import Image
        return Image
    except Exception:
        return None


def compress_image(data, ext):
    """压缩图片字节流。

    返回 (新字节, 新扩展名)。任何异常都返回原图，绝不丢图。
    """
    try:
        ext = (ext or "").lower().lstrip(".")
        # 小于等于 1MB 不处理
        if not data or len(data) <= THRESHOLD:
            return data, ext
        # GIF 动图跳过
        if ext in SKIP_EXTS:
            return data, ext

        Image = _try_import()
        if Image is None:
            return data, ext

        im = Image.open(io.BytesIO(data))
        im.load()

        # 判断透明通道
        has_alpha = (
            im.mode in ("RGBA", "LA")
            or (im.mode == "P" and "transparency" in im.info)
        )

        out_ext = "png" if has_alpha else "jpg"
        if not has_alpha and im.mode not in ("RGB", "L"):
            im = im.convert("RGB")

        # 先缩尺寸到最长边 1280
        if max(im.size) > MAX_SIDE:
            ratio = MAX_SIDE / float(max(im.size))
            new_size = (max(1, int(im.size[0] * ratio)),
                        max(1, int(im.size[1] * ratio)))
            im = im.resize(new_size, Image.LANCZOS)

        # 质量递减尝试
        quality = START_QUALITY
        best = data
        while quality >= MIN_QUALITY:
            buf = io.BytesIO()
            try:
                if out_ext == "jpg":
                    im.save(buf, format="JPEG", quality=quality, optimize=True)
                else:
                    im.save(buf, format="PNG", optimize=True)
            except Exception:
                return data, ext
            d = buf.getvalue()
            best = d
            if len(d) <= TARGET:
                return d, out_ext
            if out_ext == "png":
                # PNG 质量改不动，转 JPG 再试（仅无透明时已转，这里兜底跳出）
                break
            quality -= 6

        # 还是超限且是 PNG（有透明）→ 缩小一半尺寸再试
        if len(best) > TARGET and out_ext == "png":
            ratio = 0.7
            for _ in range(3):
                buf = io.BytesIO()
                new_size = (max(1, int(im.size[0] * ratio)),
                            max(1, int(im.size[1] * ratio)))
                im2 = im.resize(new_size, Image.LANCZOS)
                im2.save(buf, format="PNG", optimize=True)
                d = buf.getvalue()
                if len(d) <= TARGET:
                    return d, out_ext
                best = d
                ratio *= 0.8

        return best, out_ext
    except Exception:
        return data, ext


def is_background_url(url):
    """判断是否背景图路径（不压缩）"""
    return "/vipbg/" in (url or "")
