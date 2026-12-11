# -*- coding: utf-8 -*-
"""CAPTCHA_IMG_V1: 白紫科技风验证码图片

用户要求：「验证码样式不好看，搞一个独一无二的，白紫配色」

设计思路（独一无二的点在哪）：
  1. 不是传统的「输入乱码字母」，而是把数学题画成霓虹风格图形
     —— 机器要 OCR 识别一个带干扰线和扭曲的字，比识别纯文字难得多
  2. 白紫配色：浅白底 + 紫色霓虹描边 + 紫色光晕（和小德社区品牌一致）
  3. 每个字符随机旋转、上下浮动、描边粗细不同 —— 同一道题两次生成也不一样
  4. 背景有网格 + 噪点 + 弧线干扰，但不是脏乱，而是「科技感」

输出：PNG 图片，App 直接显示，不用装字体。
"""
import io
import math
import random
from PIL import Image, ImageDraw, ImageFilter, ImageFont

# 白紫配色
BG_TOP = (250, 248, 255)        # 近白带一点紫
BG_BOTTOM = (243, 238, 255)     # 淡紫
PURPLE = (139, 92, 246)          # 主紫 #8B5CF6
PURPLE_DEEP = (109, 40, 217)     # 深紫 #6D28D9
PURPLE_LIGHT = (196, 181, 253)   # 浅紫 #C4B5FD
GLOW = (167, 139, 250)           # 光晕紫

W, H = 240, 90   # 2.67:1，适合放在输入框左侧


def _font(size):
    """找一个能显示数字和符号的字体，找不到就用默认。"""
    candidates = [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
        "/usr/share/fonts/truetype/freefont/FreeSansBold.ttf",
    ]
    for p in candidates:
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            continue
    return ImageFont.load_default()


def render_captcha(text: str) -> bytes:
    """把题目文本渲染成白紫科技风 PNG，返回字节。

    text 例："8 − 6 = ?"
    """
    img = Image.new("RGB", (W * 2, H * 2), BG_TOP)   # 2 倍尺寸画，再缩小抗锯齿
    d = ImageDraw.Draw(img)
    w2, h2 = W * 2, H * 2

    # ---------- 1. 纵向渐变背景 ----------
    for y in range(h2):
        t = y / max(1, h2 - 1)
        r = int(BG_TOP[0] + (BG_BOTTOM[0] - BG_TOP[0]) * t)
        g = int(BG_TOP[1] + (BG_BOTTOM[1] - BG_TOP[1]) * t)
        b = int(BG_TOP[2] + (BG_BOTTOM[2] - BG_TOP[2]) * t)
        d.line([(0, y), (w2, y)], fill=(r, g, b))

    # ---------- 2. 科技网格（很淡，营造质感）----------
    step = 24
    for x in range(0, w2, step):
        d.line([(x, 0), (x, h2)], fill=(232, 226, 250), width=1)
    for y in range(0, h2, step):
        d.line([(0, y), (w2, y)], fill=(232, 226, 250), width=1)

    # ---------- 3. 两条紫色弧线（柔和，不压字）----------
    for _ in range(2):
        x1 = random.randint(-40, w2 // 2)
        x2 = random.randint(w2 // 2, w2 + 40)
        y1 = random.randint(-30, h2 // 2)
        y2 = random.randint(h2 // 2, h2 + 30)
        d.arc([x1, y1, x2, y2], 0, 360, fill=(221, 214, 254), width=3)

    # ---------- 4. 逐字绘制：旋转 + 浮 + 白色内芯 + 紫色描边 ----------
    total = len(text)
    font_size = 46
    # 字间距
    char_w = w2 / (total + 1.2)
    start_x = (w2 - char_w * total) / 2

    for i, ch in enumerate(text):
        fs = font_size + random.randint(-4, 4)
        font = _font(fs * 2)
        # 每字单独一张小图，方便旋转
        pad = 60
        tmp = Image.new("RGBA", (char_w.__int__() + pad * 2, h2), (0, 0, 0, 0))
        td = ImageDraw.Draw(tmp)

        bbox = td.textbbox((0, 0), ch, font=font)
        tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
        px = (tmp.width - tw) / 2 - bbox[0]
        py = (h2 - th) / 2 - bbox[1] + random.randint(-14, 14)

        # 紫色外描边（粗一点，形成霓虹感）
        for ox, oy in [(-4, 0), (4, 0), (0, -4), (0, 4), (-3, -3), (3, 3), (-3, 3), (3, -3)]:
            td.text((px + ox, py + oy), ch, font=font, fill=PURPLE_DEEP + (255,))
        # 紫色主色
        td.text((px, py), ch, font=font, fill=PURPLE + (255,))
        # 白色内芯（让字在紫色里透出来，形成立体霓虹）
        td.text((px + 1.5, py - 1.5), ch, font=font, fill=(255, 255, 255, 210))

        # 旋转
        angle = random.randint(-22, 22)
        tmp = tmp.rotate(angle, resample=Image.BICUBIC, expand=False,
                         center=(tmp.width / 2, h2 / 2))

        # 粘贴
        cx = int(start_x + char_w * i - pad + char_w / 2 - tmp.width / 2 + pad)
        img.paste(tmp, (cx, 0), tmp)

        # 字符之间的紫色小圆点（装饰）
        if i < total - 1:
            dotx = int(start_x + char_w * (i + 1))
            doty = h2 // 2 + random.randint(20, 30)
            r = random.randint(3, 5)
            d.ellipse([dotx - r, doty - r, dotx + r, doty + r], fill=PURPLE_LIGHT)

    # ---------- 5. 干扰线（细，很淡，只做点缀不压字）----------
    for _ in range(2):
        pts = []
        y = random.randint(20, h2 - 20)
        for x in range(0, w2, 20):
            pts.append((x, y + random.randint(-10, 10)))
        d.line(pts, fill=(235, 228, 252), width=2)

    # ---------- 6. 噪点 ----------
    for _ in range(90):
        x = random.randint(0, w2 - 1)
        y = random.randint(0, h2 - 1)
        d.point((x, y), fill=(226, 218, 248))

    # ---------- 7. 紫色光晕（只在外框加，不动字）----------
    # 注意：不能整体模糊，否则字会糊掉看不清。
    # 这里改成在四周画一圈柔和的紫色内阴影。
    vign = Image.new("RGB", (w2, h2), (0, 0, 0))
    vd = ImageDraw.Draw(vign)
    vd.rectangle([3, 3, w2 - 4, h2 - 4], outline=(200, 185, 250), width=6)
    vign = vign.filter(ImageFilter.GaussianBlur(8))
    img = Image.composite(
        Image.new("RGB", (w2, h2), (222, 210, 252)), img,
        vign.convert("L").point(lambda v: v // 3)
    )

    # ---------- 8. 缩回目标尺寸 ----------
    img = img.resize((W, H), Image.LANCZOS)

    buf = io.BytesIO()
    img.save(buf, format="PNG", optimize=True)
    return buf.getvalue()