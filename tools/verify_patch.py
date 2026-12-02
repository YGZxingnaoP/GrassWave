# -*- coding: utf-8 -*-
"""离线校验 .gw 补丁能否在给定光影包上全部命中（不修改源包）。

用法：python verify_patch.py
  - 校验 @version 是否与 Java 侧 Patcher.VERSION 一致
  - 对每个 (包, 补丁) 组合列出 ok / miss
"""
import os
import shutil
import sys
import tempfile
import zipfile

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))   # 项目根（本脚本在 tools/ 里）
PATCH_DIR = os.path.join(BASE, 'src', 'main', 'resources', 'assets', 'grasswave', 'patches')
JAVA_PATCHER = os.path.join(BASE, 'src', 'main', 'java', 'com', 'grasswave', 'client', 'patch', 'Patcher.java')
def _find_packs():
    """光影包目录：优先环境变量 GRASSWAVE_PACKS，其次常见布局。"""
    env = (os.environ.get('GRASSWAVE_PACKS') or '').strip().strip('"').strip("'")
    cands = [env] if env else []
    cands += [
        os.path.join(os.path.dirname(BASE), 'shaderpacks'),   # <mc>/versions/<ver>/shaderpacks
        os.path.join(BASE, 'shaderpacks'),                    # 直接放在工程里
    ]
    for c in cands:
        if c and os.path.isdir(c):
            return c
    return None


PACKS = _find_packs()

PUB = 'ComplementaryUnbound_r5.9.3.zip'
REI = 'ComplementaryReimagined_r5.8.1.zip'
IRP = 'IterationRP-Shaders-All-Versions-v0.8.26.zip'

CASES = [
    (PUB, 'complementary.gw'),
    (REI, 'complementary.gw'),
    ('ComplementaryUnbound_r5.9.3_IRLights', 'complementary.gw'),
    (IRP, 'iterationrp.gw'),
]


def read_text(path):
    with open(path, encoding='utf-8') as f:
        return f.read().replace('\r\n', '\n')


def materialize(src):
    tmp = tempfile.mkdtemp(prefix='gw_pack_')
    root = os.path.join(tmp, 'pack')

    if os.path.isdir(src):
        shutil.copytree(src, root)
        return root, tmp

    with zipfile.ZipFile(src) as z:
        z.extractall(root)

    entries = os.listdir(root)

    if len(entries) == 1 and os.path.isdir(os.path.join(root, entries[0])):
        return os.path.join(root, entries[0]), tmp

    return root, tmp


def parse(patch_file):
    rules = []
    version = 0
    lines = read_text(patch_file).split('\n')
    i = 0

    while i < len(lines):
        line = lines[i].strip()

        if line.startswith('@version '):
            version = int(line[9:].strip())
            i += 1
        elif line.startswith('@file '):
            path = line[6:].strip()
            i += 1
            body, i = block(lines, i)
            rules.append(('file', path, body, None))
        elif line.startswith('@swap-nolf '):
            path = line[11:].strip()
            i += 1
            a, i = block(lines, i)
            b, i = block(lines, i)
            rules.append(('swap-nolf', path, a, b))
        elif line.startswith('@swap-optional '):
            path = line[15:].strip()
            i += 1
            a, i = block(lines, i)
            b, i = block(lines, i)
            rules.append(('swap-optional', path, a, b))
        elif line.startswith('@swap '):
            path = line[6:].strip()
            i += 1
            a, i = block(lines, i)
            b, i = block(lines, i)
            rules.append(('swap', path, a, b))
        else:
            i += 1

    return version, rules


def block(lines, i):
    out = []
    started = False

    while i < len(lines):
        line = lines[i]

        if not started:
            if line.strip() == '<<<':
                started = True
            i += 1
            continue

        if line.strip() == '>>>':
            i += 1
            break

        out.append(line)
        i += 1

    return '\n'.join(out), i


def java_version():
    text = read_text(JAVA_PATCHER)

    for line in text.split('\n'):
        s = line.strip()

        if s.startswith('public static final int VERSION'):
            return int(s.split('=')[1].strip().rstrip(';'))

    return -1


def run(pack, patch_name, expect_version):
    if PACKS is None:
        print('=== %s <- %s' % (patch_name, pack))
        print('   找不到 shaderpacks 目录（跳过）')
        print('   设置环境变量 GRASSWAVE_PACKS=<你的 shaderpacks 路径> 后再试\n')

        return 1

    src = os.path.join(PACKS, pack)
    patch_file = os.path.join(PATCH_DIR, patch_name)

    print('=== %s <- %s' % (patch_name, pack))

    if not os.path.exists(src):
        print('   源包不存在（跳过）\n')

        return 1

    version, rules = parse(patch_file)

    if version != expect_version:
        print('   !! @version=%d 与 Patcher.VERSION=%d 不一致\n' % (version, expect_version))

        return 1

    root, tmp = materialize(src)

    try:
        ok = miss = 0

        for kind, path, a, b in rules:
            target = os.path.join(root, path.replace('/', os.sep))

            if kind == 'swap-nolf':
                a = a[:-1] if a.endswith('\n') else a
                b = b[:-1] if b.endswith('\n') else b

            if kind == 'file':
                os.makedirs(os.path.dirname(target), exist_ok=True)

                with open(target, 'w', encoding='utf-8') as f:
                    f.write(a)

                print('  WRITE ok   %s' % path)
                ok += 1
                continue

            if not os.path.isfile(target):
                print('  SWAP  MISS %s (文件不存在)' % path)
                miss += 1
                continue

            text = read_text(target)

            if a not in text:
                if b in text:
                    print('  SWAP ok(idem) %s  (已经打过了)' % path)
                    ok += 1
                    continue

                if kind == 'swap-optional':
                    print('  SWAP opt-skip %s  (包已自带，跳过)' % path)
                    ok += 1
                    continue

                print('  SWAP  MISS %s' % path)
                print('       锚点: %s' % a.strip().split('\n')[0][:70])
                miss += 1
                continue
            count = text.count(a)

            with open(target, 'w', encoding='utf-8') as f:
                f.write(text.replace(a, b))

            print('  SWAP ok    %s  (命中 %d 处)' % (path, count))
            ok += 1

        print('   结果: %d ok / %d miss\n' % (ok, miss))

        return miss
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


jv = java_version()

print('Patcher.VERSION =', jv)
print()

total = 0

for pack, patch in CASES:
    total += run(pack, patch, jv)

print('总缺失:', total)
sys.exit(0 if total == 0 else 1)
