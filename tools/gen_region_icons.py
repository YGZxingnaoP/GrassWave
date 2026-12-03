# -*- coding: utf-8 -*-
"""生成「风区」两个 16x16 图标（纯标准库，手写 PNG）。

风格与 gen_icon.py 的风球图标一致：深蓝描边 + 青蓝渐变 + 左上高光，
图标内容按需求：方形里一个箭头 / 圆形里一个箭头。

    python tools/gen_region_icons.py
"""
import os
import struct
import zlib

W = H = 16
HERE = os.path.dirname(os.path.abspath(__file__))
OUT_DIR = os.path.join(os.path.dirname(HERE), 'src', 'main', 'resources',
                       'assets', 'grasswave', 'textures', 'icons')

# 与 wind_sphere.png 同一套颜色
BODY = (120, 200, 255)
BODY_DARK = (52, 120, 200)
EDGE = (22, 38, 78)
SPEC = (238, 250, 255)

CLEAR = (0, 0, 0, 0)

# ── 形状 ─────────────────────────────────────────────────────────────
# 方形：1px 描边，外框 x/y ∈ [1, 14]（16 格里留出描边空间）
BOX_X0, BOX_Y0, BOX_X1, BOX_Y1 = 1, 2, 14, 13

# 圆形：中心 (7.5, 7.5)，半径 6.9（和风球图标同样的球感，略小一点给描边留位）
CX = CY = 7.5
R_OUT = 6.9
R_EDGE = 5.9


def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def shade(dx, dy, r, r_out):
    """左上打光的球面/平面渐变，与 gen_icon.py 同一条公式。"""
    nx, ny = dx / r_out, dy / r_out
    light = max(0.0, (-0.55 * nx) + (-0.75 * ny) + 0.55)
    base = lerp(BODY_DARK, BODY, min(1.0, max(0.0, light * 0.9 + (1.0 - r / r_out) * 0.35)))

    hx, hy = -2.6, -2.8
    hd = ((dx - hx) ** 2 + (dy - hy) ** 2) ** 0.5
    if hd < 1.7:
        base = lerp(base, SPEC, 1.0 - hd / 1.7)

    return base


def in_box(x, y):
    return BOX_X0 <= x <= BOX_X1 and BOX_Y0 <= y <= BOX_Y1


def in_circle(x, y):
    dx, dy = x - CX, y - CY
    return (dx * dx + dy * dy) ** 0.5 <= R_OUT


def arrow_mask(x, y):
    """箭头：向右。箭身 2px（y=7/8，x=3..8），箭尖 4px 宽（x=9..12），尖端留 1px 空隙。"""
    if 3 <= x <= 8 and 7 <= y <= 8:
        return True

    head = {9: (4, 11), 10: (5, 10), 11: (6, 9), 12: (7, 8)}

    if x in head:
        y0, y1 = head[x]
        return y0 <= y <= y1

    return False


def build(shape):
    rows = []
    for y in range(H):
        row = bytearray([0])
        for x in range(W):
            inside = in_box(x, y) if shape == 'box' else in_circle(x, y)

            if not inside:
                row += bytes(CLEAR)
                continue

            if arrow_mask(x, y):
                row += bytes(SPEC + (255,))
                continue

            # 描边：形状最外圈一像素
            if shape == 'box':
                border = x in (BOX_X0, BOX_X1) or y in (BOX_Y0, BOX_Y1)
                color = EDGE if border else shade(x - 7.5, y - 7.5, 3.0, 8.0)
            else:
                d = ((x - CX) ** 2 + (y - CY) ** 2) ** 0.5
                border = d > R_EDGE
                color = EDGE if border else shade(x - CX, y - CY, d, R_OUT)

            row += bytes(color + (255,))
        rows.append(bytes(row))

    raw = b''.join(rows)

    def chunk(tag, data):
        return (struct.pack('>I', len(data)) + tag + data
                + struct.pack('>I', zlib.crc32(tag + data) & 0xFFFFFFFF))

    png = b'\x89PNG\r\n\x1a\n'
    png += chunk(b'IHDR', struct.pack('>IIBBBBB', W, H, 8, 6, 0, 0, 0))
    png += chunk(b'IDAT', zlib.compress(raw, 9))
    png += chunk(b'IEND', b'')
    return png


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    for shape, name in (('box', 'wind_region_box.png'), ('sphere', 'wind_region_sphere.png')):
        data = build(shape)
        path = os.path.join(OUT_DIR, name)
        open(path, 'wb').write(data)
        print('written:', path, len(data), 'bytes')


if __name__ == '__main__':
    main()
