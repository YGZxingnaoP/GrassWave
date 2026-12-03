# -*- coding: utf-8 -*-
"""打完补丁之后做一次静态自检（不需要开游戏）：

1. 把 .gw 应用到两份源包（在临时目录里，不碰源包）；
2. 解析 #include，把入口文件展开成一份完整文本；
3. 检查"定义在使用之前"（GLSL 不允许先调用后定义，除了原型）；
4. 检查 Complementary 里没用到 saturate（那个包没定义它）；
5. 检查括号配平。

    python tools/check_shaders_static.py
"""
import os
import re
import shutil
import sys
import tempfile
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
PATCH_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "grasswave", "patches")
PACKS = os.environ.get("GRASSWAVE_PACKS") or r"D:\HMCL\.minecraft\versions\BBS_studio\shaderpacks"

# 我们自己新增/改写的函数：必须"先定义后调用"
OURS = [
    "GrassWaveOne", "GrassWaveForce", "GrassWaveApply", "GrassWavePush",
    "GrassWaveRegionAdd", "GrassWaveRegionAccum", "GrassWaveRegionForce", "GrassWaveWind",
    "GetWindRaw", "GetWindRawAt", "GetWindVector", "GetWindVectorAt", "WindVectorOf",
    "ApplyWindToWave", "FoldOffsetToWind", "GetWindLean", "GetWindSwayDir", "GetWindLift",
]

CASES = [
    ("ComplementaryUnbound_r5.9.3.zip", "complementary.gw",
     "shaders/lib/materials/materialMethods/wavingBlocks.glsl"),
    ("IterationRP-Shaders-All-Versions-v0.8.26.zip", "iterationrp.gw",
     "shaders/Lib/IndividualFunctions/WavingPlants.glsl"),
]

fails = []


def read_text(path):
    with open(path, encoding="utf-8") as f:
        return f.read().replace("\r\n", "\n")


def parse(patch_file):
    rules = []
    lines = read_text(patch_file).split("\n")
    i = 0

    def block(i):
        out = []
        started = False
        while i < len(lines):
            line = lines[i]
            if not started:
                if line.strip() == "<<<":
                    started = True
                i += 1
                continue
            if line.strip() == ">>>":
                i += 1
                break
            out.append(line)
            i += 1
        return "\n".join(out), i

    while i < len(lines):
        line = lines[i].strip()
        if line.startswith("@file "):
            path = line[6:].strip()
            i += 1
            a, i = block(i)
            rules.append(("file", path, a, None))
        elif line.startswith("@swap-nolf "):
            path = line[11:].strip()
            i += 1
            a, i = block(i)
            b, i = block(i)
            rules.append(("swap-nolf", path, a, b))
        elif line.startswith("@swap-optional "):
            path = line[15:].strip()
            i += 1
            a, i = block(i)
            b, i = block(i)
            rules.append(("swap-optional", path, a, b))
        elif line.startswith("@swap "):
            path = line[6:].strip()
            i += 1
            a, i = block(i)
            b, i = block(i)
            rules.append(("swap", path, a, b))
        else:
            i += 1

    return rules


def apply_rules(root, rules):
    for kind, path, a, b in rules:
        target = os.path.join(root, path.replace("/", os.sep))

        if kind == "file":
            os.makedirs(os.path.dirname(target), exist_ok=True)
            open(target, "w", encoding="utf-8", newline="\n").write(a)
            continue

        if kind == "swap-nolf":
            a = a[:-1] if a.endswith("\n") else a
            b = b[:-1] if b.endswith("\n") else b

        text = read_text(target)
        if a not in text:
            continue   # verify_patch.py 负责报 miss，这里只管打得上
        open(target, "w", encoding="utf-8", newline="\n").write(text.replace(a, b))


def resolve(root, entry, seen=None, depth=0):
    """把 #include "..." 递归展开（路径相对 shaders/）。"""
    if depth > 12:
        return ""

    path = os.path.join(root, entry.replace("/", os.sep))
    if not os.path.isfile(path):
        return "// missing include: %s\n" % entry

    text = read_text(path)
    out = []

    for line in text.split("\n"):
        m = re.match(r'\s*#include\s+"([^"]+)"', line)
        if m:
            inc = "shaders/" + m.group(1).lstrip("/")
            out.append(resolve(root, inc, seen, depth + 1))
        else:
            out.append(line)

    return "\n".join(out)


def strip_comments(text):
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    return re.sub(r"//[^\n]*", "", text)


def check_order(label, text):
    code = strip_comments(text)
    for name in OURS:
        m = re.search(r"\b(?:vec3|vec2|vec4|float)\s+%s\s*\(" % name, code)
        if not m:
            continue
        if code[m.end() - 1:].startswith(")") or ";" in code[m.end():code.find("{", m.end()) if "{" in code[m.end():] else 0]:
            pass
        defn = code.find("{", m.end())
        if defn < 0:
            continue
        proto = code.find(";", m.end())
        first_def = defn if (proto < 0 or proto > defn) else defn
        # 定义行之前是否已经有调用（排除原型声明本身）
        head = code[:m.start()]
        calls = [c.start() for c in re.finditer(r"\b%s\s*\(" % name, head)]
        if calls:
            fails.append("%s: %s 在定义之前就被调用了（先加原型或调整顺序）" % (label, name))


def check_balance(label, text):
    code = strip_comments(text)
    for a, b, what in (("{", "}", "花括号"), ("(", ")", "圆括号")):
        if code.count(a) != code.count(b):
            fails.append("%s: %s不配平 %d vs %d" % (label, what, code.count(a), code.count(b)))


def main():
    if not os.path.isdir(PACKS):
        print("找不到 shaderpacks: %s（设置 GRASSWAVE_PACKS）" % PACKS)
        return 1

    for pack, patch, entry in CASES:
        src = os.path.join(PACKS, pack)

        if not os.path.exists(src):
            print("跳过（源包不存在）:", pack)
            continue

        tmp = tempfile.mkdtemp(prefix="gw_sanity_")
        root = os.path.join(tmp, "pack")

        try:
            with zipfile.ZipFile(src) as z:
                z.extractall(root)

            entries = os.listdir(root)
            if len(entries) == 1 and os.path.isdir(os.path.join(root, entries[0])):
                root = os.path.join(root, entries[0])

            apply_rules(root, parse(os.path.join(PATCH_DIR, patch)))

            text = resolve(root, entry)
            label = "%s <- %s" % (patch, pack)

            check_order(label, text)
            check_balance(label, text)

            if patch == "complementary.gw" and "saturate(" in strip_comments(text):
                fails.append("%s: Complementary 里用了 saturate（该包没定义）" % label)

            print("检查完成:", label, "（展开 %d 行）" % len(text.split("\n")))
        finally:
            shutil.rmtree(tmp, ignore_errors=True)

    print()

    if fails:
        for f in fails:
            print("FAIL ", f)
        return 1

    print("全部通过：定义顺序 / 括号 / saturate")
    return 0


sys.exit(main())
