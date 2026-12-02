# -*- coding: utf-8 -*-
"""生成 16x16 像素风球体图标（无第三方依赖，手写 PNG 编码）。"""
import os
import struct
import zlib

W = H = 16
OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   'src', 'main', 'resources', 'assets', 'grasswave', 'textures', 'icons', 'wind_sphere.png')

CX = CY = 7.5
R_OUT = 7.35
R_EDGE = 6.3

# 球体主色（青蓝，与风球 guide 一致）
BODY = (120, 200, 255)
BODY_DARK = (52, 120, 200)
EDGE = (22, 38, 78)
SPEC = (235, 250, 255)


def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def shade(dx, dy, r):
    # 光照方向：左上
    nx, ny = dx / R_OUT, dy / R_OUT
    light = max(0.0, (-0.55 * nx) + (-0.75 * ny) + 0.55)

    base = lerp(BODY_DARK, BODY, min(1.0, max(0.0, light * 0.9 + (1.0 - r / R_OUT) * 0.35)))

    # 高光
    hx, hy = -2.6, -2.8
    hd = ((dx - hx) ** 2 + (dy - hy) ** 2) ** 0.5
    if hd < 1.7:
        base = lerp(base, SPEC, 1.0 - hd / 1.7)

    return base


rows = []

for y in range(H):
    row = bytearray([0])  # filter type 0
    for x in range(W):
        dx = x - CX
        dy = y - CY
        r = (dx * dx + dy * dy) ** 0.5

        if r > R_OUT:
            row += bytes((0, 0, 0, 0))
        elif r > R_EDGE:
            row += bytes(EDGE + (255,))
        else:
            row += bytes(shade(dx, dy, r) + (255,))
    rows.append(bytes(row))

raw = b''.join(rows)


def chunk(tag, data):
    return (struct.pack('>I', len(data)) + tag + data
            + struct.pack('>I', zlib.crc32(tag + data) & 0xFFFFFFFF))


png = b'\x89PNG\r\n\x1a\n'
png += chunk(b'IHDR', struct.pack('>IIBBBBB', W, H, 8, 6, 0, 0, 0))
png += chunk(b'IDAT', zlib.compress(raw, 9))
png += chunk(b'IEND', b'')

os.makedirs(os.path.dirname(OUT), exist_ok=True)
open(OUT, 'wb').write(png)
print('written:', OUT, len(png), 'bytes')
