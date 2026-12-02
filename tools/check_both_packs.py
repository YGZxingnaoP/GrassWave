# -*- coding: utf-8 -*-
"""检查 IRP 和 Complementary 两份补丁是否同步（版本取自 Patcher.VERSION）。

怎么跑都行：路径全部相对本脚本自身解析。
    python grasswave\\check_both_packs.py
    cd grasswave && python check_both_packs.py
"""
import io
import os
import re
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))          # tools/
ROOT = os.path.dirname(HERE)                               # 项目根
PATCHES = os.path.join(ROOT, "src", "main", "resources", "assets", "grasswave", "patches")
JAVA_SRC = os.path.join(ROOT, "src", "main", "java", "com", "grasswave")
# 已安装的 jar（本机产物，不在仓库里）。优先环境变量 GRASSWAVE_MODS 指向的 mods 目录。
_MODS = (os.environ.get("GRASSWAVE_MODS") or "").strip().strip('"').strip("'")
JAR = (os.path.join(_MODS, "GrassWave-1.0.1.jar") if _MODS and os.path.isdir(_MODS)
       else os.path.join(ROOT, "mods", "GrassWave-1.0.1.jar"))

GW = {
    "Complementary": os.path.join(PATCHES, "complementary.gw"),
    "IterationRP": os.path.join(PATCHES, "iterationrp.gw"),
}
JAVA = {
    "WaveRegistry": os.path.join(JAVA_SRC, "wave", "WaveRegistry.java"),
    "Mixin": os.path.join(JAVA_SRC, "mixin", "CustomUniformsBuilderMixin.java"),
    "Collector": os.path.join(JAVA_SRC, "client", "wave", "FilmWindCollector.java"),
    "Patcher": os.path.join(JAVA_SRC, "client", "patch", "Patcher.java"),
}

checks = []


def add(name, ok, detail=""):
    checks.append((name, ok, detail))


def func_body(text, name):
    m = re.search(r"vec3\s+%s\s*\(" % name, text) or re.search(r"vec2\s+%s\s*\(" % name, text)
    if not m:
        return ""
    brace = text.index("{", m.end())
    depth = 0
    i = brace
    while i < len(text):
        if text[i] == "{":
            depth += 1
        elif text[i] == "}":
            depth -= 1
            if depth == 0:
                return text[brace:i + 1]
        i += 1
    return ""


for label, path in GW.items():
    t = io.open(path, encoding="utf-8").read()

    ver = re.search(r"VERSION = (\d+)", io.open(JAVA["Patcher"], encoding="utf-8").read()).group(1)

    add("%s @version %s" % (label, ver), ("@version %s" % ver) in t)
    add(label + " 幅度用软膝、无硬平台", "float amp = GW_PUSH_CAP * mag / (GW_PUSH_CAP + max(mag, 0.0));" in t)
    add(label + " 已删掉 exp 饱和公式", "1.0 - exp(-hl)" not in t and "1.0 - exp(-fl)" not in t)
    add(label + " 有 GW_PUSH_CAP 常量", "#define GW_PUSH_CAP" in t)
    add(label + " GrassWaveOne 新签名(带 spd)", "float spd) {" in t and "vec3 GrassWaveOne(vec3 p, vec3 c, float r, float s, float e, float t, float spd)" in t)
    add(label + " 剖面是指数×紧凑窗", "float band = exp(-3.0 * u) * max(0.0, 1.0 - u * u);" in t)
    add(label + " 支撑有界(|dd|>=L 严格为 0)", "float u    = abs(dd) / L;" in t)
    add(label + " GW_TAIL_MAX <= 1.0（球心为 0）", "#define GW_TAIL_MAX 1.00" in t)
    add(label + " 剖面不再是 smoothstep(会钉住峰值)", "1.0 - smoothstep(0.0, L, abs(dd))" not in t)
    add(label + " L 用了表单 shell 作下限", "clamp(spd * GW_TAU / max(r, 1e-4), shell, GW_TAIL_MAX)" in t)
    add(label + " GW_TAU / GW_TAIL_MAX 常量", "#define GW_TAU" in t and "#define GW_TAIL_MAX" in t)

    calls = len(re.findall(r"GrassWaveOne\(p, vec3\(wave\dX, wave\dY, wave\dZ\), wave\dR, wave\dS, wave\dE, wave\dT, wave\dSpd\)", t))
    add(label + " 8 处调用都传 Spd", calls == 8, "实际 %d 处" % calls)

    n_uniform = len(re.findall(r"uniform float wave", t))
    add(label + " uniform 65 个 (8x8+1)", n_uniform == 65, "实际 %d" % n_uniform)

    add(label + " 没有 Vx/Vy/Vz 残留", ("Vx" not in t and "Vy" not in t and "Vz" not in t))
    add(label + " 没有 GW_WAKE_ 残留", "GW_WAKE_" not in t)
    add(label + " 没有 vel 参数残留", ("vec3 vel" not in t))

    spatial = len(re.findall(r"wave\dSpd;", t))
    add(label + " 8 个 Spd uniform 声明", spatial == 8, "实际 %d" % spatial)

    if label == "Complementary":
        body = func_body(t, "GrassWaveApply")
        code = re.sub(r"/\*.*?\*/", "", body, flags=re.S)   # 去掉注释再判，注释里提到 mix 不算
        add(label + " 叠加式 apply (wave.xz += push)", "wave.xz += push;" in code)
        add(label + " apply 代码里没有 mix 掉原摆动", "mix(" not in code,
            "" if "mix(" not in code else "函数体内仍有 mix")
        add(label + " 全局风 ApplyWindToWave 保持原样", "wave.xz = mix(wave.xz, dir, blend * hFrac);" in t)
    else:
        body = func_body(t, "GrassWavePush")
        code = re.sub(r"/\*.*?\*/", "", body, flags=re.S)
        add(label + " 推力返回格数、由调用方直加", "return (f / fl) * (amp * heightWeight);" in code)
        add(label + " 推力不经过 windStrength", "GrassWavePush(worldPos.xyz, heightWeight * windFade);" in t)
        add(label + " 推力不再混进 grassWave", "GrassWaveIRP" not in t)
        add(label + " 固定增益常量已删", "GW_IRP_PUSH_GAIN" not in t and "GW_IRP_LEAN" not in t)
        add(label + " 原包风仍然是 offset*windStrength", "worldPos.xz += FoldOffsetToWind(offset) * windStrength;" in t)
        add(label + " 代码里没有 mix 掉原摆动", "mix(" not in code,
            "" if "mix(" not in code else "函数体内仍有 mix")

        # ── v33：全局风向的抽搐 / 拉伸修复 ───────────────────────────
        add(label + " 噪声采样方向不再跟着风向(v33)", "gustBlend" not in t and "WIND_GUST_LENGTH" not in t)
        add(label + " 不再有改写噪声采样方向的那条规则", "@swap" not in t or "vec2 uv = (worldPos.xz + timer * vec2(5.0, -1.0)) * 0.05;" not in t)
        add(label + " 倒伏按格给(WIND_LEAN_BLOCKS)", "#define WIND_LEAN_BLOCKS 0.50" in t)
        add(label + " 倒伏量不乘 windStrength", "GetWindLean(vec2(-0.05, 0.02) * rainAmp.x * windStrength, heightWeight, windFade)" in t)
        add(label + " 高度权重 heightWeight 存在", "float heightWeight = step(gl_MultiTexCoord0.y, mc_midTexCoord.y);" in t)
        add(label + " 竖直项不再用 windLean 的 cos", "cos(max(abs(windLean.x) * 2.0" not in t)
        add(label + " 视距淡出存进 windFade", "float windFade = 1.0;" in t and "windStrength *= windFade;" in t)
        add(label + " 原包 grassWeight 数字没被改", "grassWeight = grassWeight * 0.6;" in t and "grassWeight = grassWeight * 0.6 + 0.6;" in t)
        add(label + " 有最低支持版本标注", "@minpack " in t)

for label, path in JAVA.items():
    t = io.open(path, encoding="utf-8").read()

    if label == "WaveRegistry":
        add("Java WaveRegistry.getSPD", "public static float getSPD(int i)" in t)
        add("Java submit 带 frontSpeed", "float frontSpeed)" in t)
        add("Java 无 VX/VY/VZ 残留", "getVX" not in t and "private static final float[] VX" not in t)
    elif label == "Mixin":
        add("Java Mixin 注册 wave{n}Spd", '"Spd"' in t)
        add("Java Mixin 无 Vx/Vy/Vz 注册", '"Vx"' not in t and '"Vy"' not in t and '"Vz"' not in t)
    elif label == "Collector":
        add("Java Collector 调 frontSpeed", "frontSpeed(entity" in t)
        add("Java Collector EMA 平滑", "p.speed += (raw - p.speed) * a;" in t)
    elif label == "Patcher":
        m = re.search(r"VERSION = (\d+)", t)
        add("Java Patcher.VERSION = %s" % ver, bool(m) and m.group(1) == ver, "实际 %s" % (m.group(1) if m else "?"))

# jar 内实际内容（仓库里没有 mods/ 就跳过 —— 那是本机产物）
if os.path.isfile(JAR):
    with zipfile.ZipFile(JAR) as z:
        for label, name in (("Complementary", "complementary.gw"), ("IterationRP", "iterationrp.gw")):
            t = z.read("assets/grasswave/patches/" + name).decode("utf-8")
            add("jar 内 %s 是 v%s" % (label, ver), ("@version %s" % ver) in t)
            add("jar 内 %s 有 Spd" % label, "wave1Spd" in t)
            add("jar 内 %s 有软膝幅度" % label, "GW_PUSH_CAP * mag" in t)
        cls = z.read("com/grasswave/wave/WaveRegistry.class")
        add("jar 内含新 WaveRegistry.class", b"getSPD" in cls)
        add("jar 内含新 Mixin.class", b"Spd" in z.read("com/grasswave/mixin/CustomUniformsBuilderMixin.class"))
else:
    print("(skip) 找不到 %s —— 只检查源码，跳过 jar 内检查" % JAR)
    print()

bad = 0
for name, ok, detail in checks:
    if not ok:
        bad += 1
    print("%s  %-46s %s" % ("OK  " if ok else "FAIL", name, detail))

print()
print("共 %d 项，失败 %d 项" % (len(checks), bad))
