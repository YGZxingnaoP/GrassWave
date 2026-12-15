# -*- coding: utf-8 -*-
"""给教学截图打红框 + 编号，输出 webp（放到 docs/images）。

跑法：python tools\\annotate_shots.py   （在项目根目录）
"""
import os
import time

from PIL import Image, ImageDraw, ImageFont

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC_OLD = os.path.join(BASE, 'docs', 'art', 'tuition')
SRC_112 = os.path.join(BASE, 'docs', 'art', 'tuition_1.1.2')
ART = os.path.join(BASE, 'docs', 'art')
OUT = os.path.join(BASE, 'docs', 'images')

RED = (255, 32, 32, 255)
WIDTH = 5
TARGET_W = 1400

# 格式：(目录, 源文件名, 输出名, [(x1, y1, x2, y2, 编号, 编号x, 编号y), ...])
JOBS = [
    (SRC_OLD, '1着色器patch.png', '01-patch.webp', [
        (1046, 543, 1845, 790, '1', 1018, 666),     # 源包列表
        (1046, 822, 1845, 926, '2', 1018, 874),     # 补丁列表
        (1044, 1017, 1847, 1072, '3', 1018, 1044),  # 一键补丁
    ]),
    (SRC_112, '2全局风曲线.png', '02-curves.webp', [
        (466, 1048, 728, 1296, '1', 428, 1172),     # 5 条全局风曲线轨道
        (2164, 611, 2553, 674, '2', 2124, 642),     # 编辑关键帧
    ]),
    (SRC_112, '4风球参数.png', '03-sphere.webp', [
        (8, 390, 459, 457, '1', 330, 424),          # 左侧列表里的「风球」
        (530, 1220, 770, 1412, '2', 810, 1316),     # 时间轴上的 4 个参数
    ]),
    (SRC_112, '5风箱参数.png', '04-region.webp', [
        (8, 390, 459, 457, '1', 44, 494),           # 左侧列表里的「风箱」
        (530, 882, 770, 1458, '2', 810, 1170),      # 时间轴上的 12 个参数
    ]),
    (SRC_112, '3风球与风箱.png', '06-morph.webp', [
        (4, 1080, 224, 1142, '1', 266, 1111),       # 「风球 2」分类标题行
        (20, 1152, 396, 1396, '2', 438, 1274),      # 两个图标：蓝球 / 蓝色箭头
    ]),
]


def font(size):
    try:
        return ImageFont.load_default(size=size)
    except Exception:
        return ImageFont.load_default()


def annotate(src_path, dst_name, boxes):
    im = Image.open(src_path).convert('RGB')
    w, h = im.size
    d = ImageDraw.Draw(im, 'RGBA')
    f = font(int(w * 0.019))

    for x1, y1, x2, y2, label, cx, cy in boxes:
        d.rectangle([x1, y1, x2, y2], outline=RED, width=WIDTH)

        r = int(w * 0.0126)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=RED)
        d.text((cx, cy), label, fill=(255, 255, 255, 255), font=f, anchor='mm')

    if w > TARGET_W:
        im = im.resize((TARGET_W, round(h * TARGET_W / w)), Image.LANCZOS)

    out = os.path.join(OUT, dst_name)

    for attempt in range(5):
        try:
            im.save(out, 'WEBP', quality=86, method=6)
            break
        except OSError:
            if attempt == 4:
                raise
            time.sleep(0.4)
    print('%-18s -> %-22s %dx%d  %.0f KB' % (os.path.basename(src_path), dst_name, im.width, im.height,
                                             os.path.getsize(out) / 1024))


os.makedirs(OUT, exist_ok=True)

for folder, name, dst, boxes in JOBS:
    annotate(os.path.join(folder, name), dst, boxes)

# 横幅：titlepost.png（2560x993）压成 webp
im = Image.open(os.path.join(ART, 'titlepost.png')).convert('RGB')
im.save(os.path.join(OUT, 'banner.webp'), 'WEBP', quality=90, method=6)
print('%-18s -> %-22s %dx%d  %.0f KB' % ('titlepost.png', 'banner.webp', im.width, im.height,
                                         os.path.getsize(os.path.join(OUT, 'banner.webp')) / 1024))
