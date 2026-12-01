# -*- coding: utf-8 -*-
"""把两份 .gw 统一成 LF（先完整读出，再写回）。路径相对本脚本自身解析。"""
import io
import os

BASE = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                    'src', 'main', 'resources', 'assets', 'grasswave', 'patches')

for name in ['complementary.gw', 'iterationrp.gw']:
    path = os.path.join(BASE, name)

    with io.open(path, encoding='utf-8', newline='') as f:
        text = f.read()

    crlf = text.count('\r\n')
    text = text.replace('\r\n', '\n').replace('\r', '\n')

    with io.open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)

    print('%s: 规范化 %d 个 CRLF，%d 字节' % (name, crlf, len(text)))
