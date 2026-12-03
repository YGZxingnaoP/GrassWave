# -*- coding: utf-8 -*-
"""给教学截图打红框 + 编号，输出 webp（放到 docs/images）。

跑法：python tools\\annotate_shots.py   （在项目根目录）
"""
import os
import time

from PIL import Image, ImageDraw, ImageFont

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(BASE, 'docs', 'art', 'tuition')
ART = os.path.join(BASE, 'docs', 'art')
OUT = os.path.join(BASE, 'docs', 'images')

RED = (255, 32, 32, 255)
WIDTH = 4
TARGET_W = 1400

SHOTS = {
    '1着色器patch.png': ('01-patch.webp', [
        (1046, 543, 1845, 790, '1', 1018, 666),     # 源包列表
        (1046, 822, 1845, 926, '2', 1018, 874),     # 补丁列表
        (1044, 1017, 1847, 1072, '3', 1018, 1044),  # 一键补丁
    ]),
    '2光影曲线.png': ('02-curves.webp', [
        (410, 962, 705, 1168, '1', 382, 1065),      # 4 条光影曲线轨道
        (2108, 612, 2520, 668, '2', 2078, 640),     # 编辑关键帧
    ]),
}

# 用户自己截的新图：源图放在 docs/art/tuition，标注结果写进 docs/images
# 格式：(x1, y1, x2, y2, 编号, 编号x, 编号y)
# 框的边界是用 build/tmp/profile.py / scan.py 逐像素扫出来的（列表行高固定 40px，
# 选中行 y 263..302 起算），只框 UI 面板，不框 3D 画面；编号贴着框放
NEW_SHOTS = {
    '5风球-源.png': ('03-sphere.webp', [
        (4, 261, 292, 304, '1', 22, 322),        # 表单列表里的「风球」
        (300, 806, 545, 942, '2', 318, 824),     # 时间轴上的四个参数
    ]),
    '6风箱-源.png': ('04-region.webp', [
        (4, 302, 292, 344, '1', 22, 362),        # 表单列表里的「风箱」
        (297, 680, 548, 972, '2', 315, 698),     # 时间轴上的九个参数
    ]),
    '7风箱旋转-源.png': ('05-region-rotated.webp', [
        (4, 261, 292, 344, '1', 22, 362),        # 两个风箱
    ]),
    '8Morph分类-源.png': ('06-morph.webp', [
        (6, 722, 130, 756, '1', 152, 739),       # 「风球 2」分类标题行
        (36, 810, 234, 882, '2', 258, 846),      # 两个图标：蓝球 / 蓝色箭头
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
    f = font(int(w * 0.019))

    for box in boxes:
        if isinstance(box[0], (tuple, list)):        # 老格式：((x1,y1,x2,y2), '编号')
            (x1, y1, x2, y2), label = box
        else:                                        # 新格式：(x1,y1,x2,y2,'编号',编号x,编号y)
            x1, y1, x2, y2, label = box[:5]

        # 第 6/7 个值 = 编号写在哪（贴着框放，不要飘）
        cx = box[5] if len(box) > 5 and not isinstance(box[0], (tuple, list)) else x1 + int(w * 0.012)
        cy = box[6] if len(box) > 6 and not isinstance(box[0], (tuple, list)) else y1 + int(w * 0.012)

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
            time.sleep(0.4)      # 图片浏览器可能短暂占用目标文件
    print('%-18s -> %-16s %dx%d  %.0f KB' % (os.path.basename(src_path), dst_name, im.width, im.height,
                                             os.path.getsize(out) / 1024))


os.makedirs(OUT, exist_ok=True)

for name, (dst, boxes) in SHOTS.items():
    annotate(os.path.join(SRC, name), dst, boxes)

for name, (dst, boxes) in NEW_SHOTS.items():
    annotate(os.path.join(SRC, name), dst, boxes)

# 横幅：titlepost.png（2560x993）压成 webp
im = Image.open(os.path.join(ART, 'titlepost.png')).convert('RGB')
im.save(os.path.join(OUT, 'banner.webp'), 'WEBP', quality=90, method=6)
print('%-18s -> %-16s %dx%d  %.0f KB' % ('titlepost.png', 'banner.webp', im.width, im.height,
                                         os.path.getsize(os.path.join(OUT, 'banner.webp')) / 1024))
