# -*- coding: utf-8 -*-
"""检查 docs/images 里的 webp 是否正常（帧数/尺寸）。"""
import os

from PIL import Image

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
IMG = os.path.join(BASE, 'docs', 'images')

for name in sorted(os.listdir(IMG)):
    p = os.path.join(IMG, name)
    im = Image.open(p)
    print('%-18s %4dx%-4d frames=%-3d %6.0f KB' % (name, im.width, im.height,
                                                   getattr(im, 'n_frames', 1),
                                                   os.path.getsize(p) / 1024))
