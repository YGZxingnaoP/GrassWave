# -*- coding: utf-8 -*-
"""给教学截图打红框 + 编号，输出 webp（放到 docs/images）。

跑法：python tools\\annotate_shots.py   （在项目根目录）
"""
import os

from PIL import Image, ImageDraw, ImageFont

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(BASE, 'docs', 'art', 'tuition')
ART = os.path.join(BASE, 'docs', 'art')
OUT = os.path.join(BASE, 'docs', 'images')

RED = (255, 32, 32, 255)
WIDTH = 6
TARGET_W = 1400

SHOTS = {
    '1着色器patch.png': ('01-patch.webp', [
        ((1046, 543, 1845, 790), '1'),      # 源包列表
        ((1046, 822, 1845, 926), '2'),      # 补丁列表
        ((1044, 1017, 1847, 1072), '3'),    # 一键补丁
    ]),
    '2光影曲线.png': ('02-curves.webp', [
        ((410, 962, 705, 1168), '1'),       # 4 条光影曲线轨道
        ((2108, 612, 2520, 668), '2'),      # 编辑关键帧
    ]),
    '3风球.png': ('03-form.webp', [
        ((5, 1078, 400, 1385), '1'),        # 「风球」分类 + 图标
    ]),
    '4风球参数.png': ('04-params.webp', [
        ((418, 1162, 806, 1395), '1'),      # radius / strength / falloff / shell
    ]),
}


def font(size):
    try:
        return ImageFont.load_default(size=size)
    except Exception:
        return ImageFont.load_default()


def annotate(src_path, dst_name, boxes):
    im = Image.open(src_path).convert('RGB')
    w, h = im.size
    d = ImageDraw.Draw(im, 'RGBA')
    f = font(int(w * 0.016))

    for (x1, y1, x2, y2), label in boxes:
        d.rectangle([x1, y1, x2, y2], outline=RED, width=WIDTH)
        # 编号徽标挂在框左上角外侧
        r = int(w * 0.011)
        cx = max(r + WIDTH, x1 - r - 4)
        cy = max(r + WIDTH, y1 - r - 4)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=RED)
        tw = d.textlength(label, font=f)
        d.text((cx - tw / 2, cy - r * 0.85), label, fill=(255, 255, 255, 255), font=f)

    if w > TARGET_W:
        im = im.resize((TARGET_W, round(h * TARGET_W / w)), Image.LANCZOS)

    out = os.path.join(OUT, dst_name)
    im.save(out, 'WEBP', quality=86, method=6)
    print('%-18s -> %-16s %dx%d  %.0f KB' % (os.path.basename(src_path), dst_name, im.width, im.height,
                                             os.path.getsize(out) / 1024))


os.makedirs(OUT, exist_ok=True)

for name, (dst, boxes) in SHOTS.items():
    annotate(os.path.join(SRC, name), dst, boxes)

# 横幅：titlepost.png（2560x993）压成 webp
im = Image.open(os.path.join(ART, 'titlepost.png')).convert('RGB')
im.save(os.path.join(OUT, 'banner.webp'), 'WEBP', quality=90, method=6)
print('%-18s -> %-16s %dx%d  %.0f KB' % ('titlepost.png', 'banner.webp', im.width, im.height,
                                         os.path.getsize(os.path.join(OUT, 'banner.webp')) / 1024))
