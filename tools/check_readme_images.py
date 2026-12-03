# -*- coding: utf-8 -*-
"""检查 README 里引用的图片是否都存在，以及 docs/images 里是否有无人引用的孤儿图。

跑法：python tools\\check_readme_images.py
"""
import io
import os
import re

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
IMG = os.path.join(BASE, 'docs', 'images')

used = set()

for name in ('README.md', 'README.en.md'):
    path = os.path.join(BASE, name)
    text = io.open(path, encoding='utf-8').read()
    refs = set(re.findall(r'docs/images/([^)"\s]+)', text))
    used |= refs

    missing = sorted(r for r in refs if not os.path.exists(os.path.join(IMG, r)))

    print('%-12s 引用 %2d 张，缺失 %d 张%s' % (name, len(refs), len(missing),
                                          ('：' + ', '.join(missing)) if missing else ''))

have = set(os.listdir(IMG))
orphans = sorted(have - used)
print('孤儿图（没被任何 README 引用）：%s' % (', '.join(orphans) if orphans else '无'))
