# -*- coding: utf-8 -*-
"""检查 IRP 和 Complementary 两份补丁是否同步（版本取自 Patcher.VERSION）。

怎么跑都行：路径全部相对本脚本自身解析。
    python grasswave\\tools\\check_both_packs.py
    cd grasswave && python tools/check_both_packs.py

环境变量 GRASSWAVE_MODS 可指向装好 jar 的 mods 目录（例如
D:\\HMCL\\.minecraft\\versions\\BBS_studio\\mods），脚本会额外检查 jar 内实际内容。
"""
import io
import os
import re
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))          # tools/
ROOT = os.path.dirname(HERE)                               # 项目根
PATCHES = os.path.join(ROOT, "src", "main", "resources", "assets", "grasswave", "patches")
JAVA_SRC = os.path.join(ROOT, "src", "main", "java", "com", "grasswave")
GRADLE_PROPS = os.path.join(ROOT, "gradle.properties")
# 已安装的 jar（本机产物，不在仓库里）。优先环境变量 GRASSWAVE_MODS 指向的 mods 目录。
_MODS = (os.environ.get("GRASSWAVE_MODS") or "").strip().strip('"').strip("'")
JAR_NAME = "GrassWave-1.1.0.jar"
JAR = (os.path.join(_MODS, JAR_NAME) if _MODS and os.path.isdir(_MODS)
       else os.path.join(ROOT, "mods", JAR_NAME))

GW = {
    "Complementary": os.path.join(PATCHES, "complementary.gw"),
    "IterationRP": os.path.join(PATCHES, "iterationrp.gw"),
}
JAVA = {
    "WaveRegistry": os.path.join(JAVA_SRC, "wave", "WaveRegistry.java"),
    "RegionRegistry": os.path.join(JAVA_SRC, "wave", "RegionRegistry.java"),
    "Mixin": os.path.join(JAVA_SRC, "mixin", "CustomUniformsBuilderMixin.java"),
    "Collector": os.path.join(JAVA_SRC, "client", "wave", "FilmWindCollector.java"),
    "Patcher": os.path.join(JAVA_SRC, "client", "patch", "Patcher.java"),
    "Form": os.path.join(JAVA_SRC, "form", "WindRegionForm.java"),
    "GuideRenderer": os.path.join(JAVA_SRC, "client", "render", "WindRegionGuideRenderer.java"),
    "FormRenderer": os.path.join(JAVA_SRC, "client", "render", "WindRegionFormRenderer.java"),
    "ServerOwned": os.path.join(JAVA_SRC, "GrassWaveClient.java"),
}

# 风箱 uniform：每风箱 17 个（含旋转四元数），共 4 风箱 + regionCount = 69
REGION_FIELDS = ["X", "Y", "Z", "HX", "HY", "HZ", "DX", "DY", "DZ", "E", "T", "S", "QX", "QY", "QZ", "QW", "M"]
REGION_UNIFORMS = ["rg%d%s" % (i, f) for i in range(1, 5) for f in REGION_FIELDS] + ["regionCount"]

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


def read(path):
    return io.open(path, encoding="utf-8").read()


version = re.search(r"VERSION = (\d+)", read(JAVA["Patcher"])).group(1)

gw_versions = set(re.findall(r"@version (\d+)", read(GW["Complementary"]) + read(GW["IterationRP"])))

add("补丁版本 = .gw 的 @version（%s）" % version, gw_versions == {version},
    "实际 .gw %s" % ("/".join(sorted(gw_versions)) or "无"))
add("模组版本是 1.1.0", re.search(r"mod_version=([\d.]+)", read(GRADLE_PROPS)).group(1) == "1.1.0",
    "实际 %s" % re.search(r"mod_version=([\d.]+)", read(GRADLE_PROPS)).group(1))

for label, path in GW.items():
    t = read(path)

    add("%s @version %s" % (label, version), ("@version %s" % version) in t)
    add(label + " 幅度用软膝、无硬平台", "float amp = GW_PUSH_CAP * mag / (GW_PUSH_CAP + max(mag, 0.0));" in t)
    add(label + " 已删掉 exp 饱和公式", "1.0 - exp(-hl)" not in t and "1.0 - exp(-fl)" not in t)
    add(label + " 有 GW_PUSH_CAP 常量", "#define GW_PUSH_CAP" in t)
    add(label + " GrassWaveOne 新签名(带 spd)",
        "vec3 GrassWaveOne(vec3 p, vec3 c, float r, float s, float e, float t, float spd)" in t)
    add(label + " 剖面是指数×紧凑窗", "float band = exp(-3.0 * u) * max(0.0, 1.0 - u * u);" in t and
        "float u    = abs(dd) / L;" in t)
    add(label + " GW_TAIL_MAX <= 1.0（球心为 0）", "#define GW_TAIL_MAX" in t and "1.00" in t)
    add(label + " 剖面不再是 smoothstep(会钉住峰值)", "1.0 - smoothstep(0.0, L, abs(dd))" not in t)
    add(label + " L 用了表单 shell 作下限", "clamp(spd * GW_TAU / max(r, 1e-4), shell, GW_TAIL_MAX)" in t)
    add(label + " GW_TAU / GW_TAIL_MAX 常量", "#define GW_TAU" in t and "#define GW_TAIL_MAX" in t)

    calls = len(re.findall(r"GrassWaveOne\(p, vec3\(wave\dX, wave\dY, wave\dZ\), wave\dR, wave\dS, wave\dE, wave\dT, wave\dSpd\)", t))
    add(label + " 8 处调用都传 Spd", calls == 8, "实际 %d 处" % calls)

    n_uniform = len(re.findall(r"uniform float wave", t))
    add(label + " 风球 uniform 65 个 (8x8+1)", n_uniform == 65, "实际 %d" % n_uniform)

    add(label + " 没有 Vx/Vy/Vz 残留", ("Vx" not in t and "Vy" not in t and "Vz" not in t))
    add(label + " 没有 GW_WAKE_ 残留", "GW_WAKE_" not in t)
    add(label + " 没有 vel 参数残留", "vec3 vel" not in t)

    spatial = len(re.findall(r"wave\dSpd;", t))
    add(label + " 8 个 Spd uniform 声明", spatial == 8, "实际 %d" % spatial)

    # ── 风区（v34）────────────────────────────────────────────────
    missing = [n for n in REGION_UNIFORMS if ("uniform float %s;" % n) not in t]
    add(label + " 风区 uniform 53 个全在", not missing,
        "" if not missing else "缺 %s" % ", ".join(missing[:4]))
    add(label + " GW_REGION_COUNT = 4", "#define GW_REGION_COUNT 4" in t)
    add(label + " GW_REGION_WIND_SCALE = 0.76", "#define GW_REGION_WIND_SCALE 0.76" in t)
    add(label + " 每区域空槽位早退(防除零)", "if (h.x <= 0.001) return;" in t and
        all(("rg%dHX > 0.001" % i) in t for i in range(1, 5)))
    add(label + " regionCount = 0 时早退", "if (regionCount < 0.5) return;" in t)
    add(label + " spread 用 min(H) 换算", "float halfRef = min(h.x, min(h.y, h.z));" in t and
        "float k       = s / max(halfRef, 1e-3);" in t)
    add(label + " 填充钳到 0（不是钳到负数）", "float dd   = (fill > 0.5) ? max(ddRaw, 0.0) : ddRaw;" in t)
    add(label + " 替换向量是和、不加 clamp", "vrep += dv * GW_REGION_WIND_SCALE * occ;" in t)
    add(label + " 有 GetWindRaw / GetWindRawAt", "vec3 GetWindRaw()" in t and "vec3 GetWindRawAt(vec3 pos)" in t)
    add(label + " 有 GrassWaveWind（替换接管）", "vec3 GrassWaveWind(vec3 raw, vec3 pos)" in t)

    if label == "Complementary":
        body = func_body(t, "GrassWaveApply")
        code = re.sub(r"/\*.*?\*/", "", body, flags=re.S)   # 去掉注释再判，注释里提到 mix 不算
        add(label + " 球与箱各自算再相加（不再先求和归一化）",
            "vec3 fSp = GrassWaveForce(p);" in code and
            "GrassWaveRegionAccum(GrassWaveRegionSamplePos(worldPos, gwPlantBaseY), fRg, vrep, takeOver, profSum);" in code)
        add(label + " 球：加法 + 软膝，hl 只取水平（加风箱不改球的手感）",
            "float hlSp = length(fSp.xz);" in code and
            "pushSp = (fSp / hlSp) * amp;" in code and
            "wave.xz += pushSp.xz;" in code)
        add(label + " 不再用 regionCount 切换 hl", "? length(f.xz) : length(f);" not in t)
        add(label + " 箱：梳理式，按 profSum 加权（盒外一个像素都不动）",
            "float cover = clamp(profSum, 0.0, 1.0);" in code and
            "vec2 combed = D * (along + GW_REGION_LEAN * hRg) + P * (cross * WIND_CROSS_SCALE);" in code and
            "wave.xz = mix(wave.xz, combed, cover);" in code)
        add(label + " 箱幅度与全局同档（0.5 / 单位 |dir|，不走软膝）",
            "#define GW_REGION_LEAN 0.50" in t and "GW_REGION_LEAN * hRg" in code)
        add(label + " profSum 贯通 RegionAdd / Accum",
            "inout float profSum) {" in t and "out float profSum) {" in t and
            t.count("occAdd, occRep, profSum);") == 4)
        add(label + " 风箱按植物根部采样（整株一个推力，接缝连续）",
            "vec3 GrassWaveRegionSamplePos(vec3 worldPos, float baseY) {" in t and
            "p.y = baseY + 0.5 - cameraPosition.y;" in t and
            "GrassWaveRegionAccum(GrassWaveRegionSamplePos(worldPos, gwPlantBaseY), fRg, vrep, takeOver, profSum);" in code)
        add(label + " 风球仍然逐顶点采样（球面梯度不动）", "vec3 fSp = GrassWaveForce(p);" in code)
        add(label + " 根部 Y 走文件级变量（不动 DoWave_* 签名）",
            "float gwPlantBaseY;" in t and
            "gwPlantBaseY = floor(worldPos.y - 0.5);" in t)
        add(label + " 全局风 ApplyWindToWave 保持原样", "wave.xz = mix(wave.xz, dir, blend * hFrac);" in t)
        add(label + " 全局风带 pos 参数", "vec3 ApplyWindToWave(vec3 wave, float leanAmount, vec3 pos)" in t and
            "wave = ApplyWindToWave(wave, WIND_LEAN_FOLIAGE, playerPos.xyz + cameraPosition.xyz);" in t and
            "wave = ApplyWindToWave(wave, WIND_LEAN_LEAVES, playerPos.xyz + cameraPosition.xyz);" in t)
        add(label + " lift 读 GetWindRawAt(pos).y", "GetWindRawAt(pos).y * WIND_LIFT_SCALE" in t)
    else:
        body = func_body(t, "GrassWavePush")
        code = re.sub(r"/\*.*?\*/", "", body, flags=re.S)
        add(label + " 球推力返回格数、由调用方直加", "return (f / fl) * (amp * heightWeight);" in code)
        add(label + " 球推力只算风球（箱已分离）", "GrassWaveForce(p).xz" in code and
            "GrassWaveRegionForce" not in code)
        add(label + " 箱水平推力单独注入（0.5 × dir，与全局同档）",
            "vec2 regionLean = GrassWaveRegionLean(gwSamplePos, plantBaseY, heightWeight * windFade);" in t and
            "return fadd.xz * (WIND_LEAN_BLOCKS * heightWeight);" in t)
        add(label + " 箱竖直分量单独注入（0.5 × dir.y）",
            "worldPos.y  += GrassWaveRegionLift(gwSamplePos, plantBaseY, heightWeight * windFade);" in t and
            "return fadd.y * (WIND_LEAN_BLOCKS * heightWeight);" in t)
        add(label + " 盒内梳理摆动方向（在全局 fold 之后，和 comp 同顺序）",
            "worldPos.xz += GrassWaveComb(FoldOffsetToWind(offset, gwSamplePos), gwSamplePos, plantBaseY) * windStrength;" in t and
            "return mix(off, combed, cover);" in t)
        add(label + " profSum 贯通 RegionAdd / Accum",
            "inout float profSum) {" in t and "out float profSum) {" in t and
            t.count("occAdd, occRep, profSum);") == 4)
        add(label + " 风箱按植物根部采样（整株一个推力，接缝连续）",
            "vec3 GrassWaveRegionSamplePos(vec3 worldPos, float baseY) {" in t and
            "p.y = baseY + 0.5 - cameraPosition.y;" in t and
            t.count("GrassWaveRegionAccum(GrassWaveRegionSamplePos(worldPos, baseY), fadd, vrep, takeOver, profSum);") == 3 and
            "float plantBaseY = floor(worldPos.y - 0.5);" in t)
        add(label + " 采样用位移前的坐标（否则 位移→采样→更大位移 正反馈）",
            "vec3 gwSamplePos = worldPos.xyz;" in t and
            "worldPos.xz += GrassWavePush(gwSamplePos, heightWeight * windFade) + regionLean;" in t and
            "GetWindLift(gwSamplePos)" in t and
            "GetWindLean(vec2(-0.05, 0.02) * rainAmp.x * windStrength, heightWeight, windFade, gwSamplePos)" in t)
        add(label + " 推力不经过 windStrength", "GrassWavePush(gwSamplePos, heightWeight * windFade)" in t)
        add(label + " 推力不再混进 grassWave", "GrassWaveIRP" not in t)
        add(label + " 固定增益常量已删", "GW_IRP_PUSH_GAIN" not in t and "GW_IRP_LEAN" not in t)
        add(label + " 原包风仍然是 offset*windStrength（没被乘进推力）",
            "GrassWaveComb(FoldOffsetToWind(offset, gwSamplePos), gwSamplePos, plantBaseY) * windStrength;" in t)
        add(label + " 球推力函数里没有 mix 掉原摆动", "mix(" not in code,
            "" if "mix(" not in code else "函数体内仍有 mix")
        add(label + " 各风函数都带 pos",
            "vec2 FoldOffsetToWind(vec2 offset, vec3 pos)" in t and
            "vec2 GetWindLean(vec2 fallback, float heightWeight, float fade, vec3 pos)" in t and
            "vec3 GetWindSwayDir(vec3 fallbackDir, vec3 pos)" in t and
            "float GetWindLift(vec3 pos)" in t and
            "vec4 GetWindVector(vec3 pos)" in t)
        add(label + " lift 读 GetWindRawAt(pos).y", "GetWindRawAt(pos).y * WIND_LIFT_SCALE" in t)

        # ── v33：全局风向的抽搐 / 拉伸修复 ───────────────────────────
        add(label + " 噪声采样方向不再跟着风向(v33)", "gustBlend" not in t and "WIND_GUST_LENGTH" not in t)
        add(label + " 不再有改写噪声采样方向的那条规则",
            "vec2 uv = (worldPos.xz + timer * vec2(5.0, -1.0)) * 0.05;" not in t)
        add(label + " 倒伏按格给(WIND_LEAN_BLOCKS)", "#define WIND_LEAN_BLOCKS 0.50" in t)
        add(label + " 倒伏量不乘 windStrength",
            "GetWindLean(vec2(-0.05, 0.02) * rainAmp.x * windStrength, heightWeight, windFade, gwSamplePos)" in t)
        add(label + " 高度权重 heightWeight 存在",
            "float heightWeight = step(gl_MultiTexCoord0.y, mc_midTexCoord.y);" in t)
        add(label + " 竖直项不再用 windLean 的 cos", "cos(max(abs(windLean.x) * 2.0" not in t)
        add(label + " 视距淡出存进 windFade", "float windFade = 1.0;" in t and "windStrength *= windFade;" in t)
        add(label + " 原包 grassWeight 数字没被改",
            "grassWeight = grassWeight * 0.6;" in t and "grassWeight = grassWeight * 0.6 + 0.6;" in t)
        add(label + " 有最低支持版本标注", "@minpack " in t)

# ── Java ────────────────────────────────────────────────────────────
mix = read(JAVA["Mixin"])
for label, path in JAVA.items():
    t = read(path)

    if label == "WaveRegistry":
        add("Java WaveRegistry.getSPD", "public static float getSPD(int i)" in t)
        add("Java submit 带 frontSpeed", "float frontSpeed)" in t)
        add("Java 无 VX/VY/VZ 残留", "getVX" not in t and "private static final float[] VX" not in t)
    elif label == "RegionRegistry":
        add("Java RegionRegistry.MAX_REGIONS = 4", "public static final int MAX_REGIONS = 4;" in t)
        add("Java 空槽位 HX=HY=HZ=0",
            "HX[i] = 0.0F;" in t and "HY[i] = 0.0F;" in t and "HZ[i] = 0.0F;" in t)
        add("Java endFrame 相机相减", "(float) (e.x - camX)" in t)
        add("Java 17 个 getter",
            all(("public static float get%s(int i)" % f) in t for f in REGION_FIELDS))
    elif label == "Mixin":
        add("Java Mixin 注册 wave{n}Spd", '"Spd"' in t)
        add("Java Mixin 无 Vx/Vy/Vz 注册", '"Vx"' not in t and '"Vy"' not in t and '"Vz"' not in t)
        fields = re.findall(r'"rg" \+ n \+ "(\w+)"', t)
        add("Java Mixin 风区 uniform 13 个/区域", fields == REGION_FIELDS,
            "实际 %s" % ",".join(fields))
        add("Java Mixin 注册 regionCount", '"regionCount"' in t)
    elif label == "Collector":
        add("Java Collector 调 frontSpeed", "frontSpeed(entity" in t)
        add("Java Collector EMA 平滑", "p.speed += (raw - p.speed) * a;" in t)
        add("Java Collector 提交风区", "RegionRegistry.submit(" in t)
        add("Java Collector 半长 = BASE_HALF x scale",
            "base * sx, base * sy, base * sz," in t and "Math.abs(transform.scale.x)" in t)
        add("Java Collector 打包 M 位",
            "(region.box.get() ? 1 : 0) | (region.fill.get() ? 2 : 0) | (region.replace.get() ? 4 : 0)" in t)
    elif label == "Form":
        for field in ("box", "dirX", "dirY", "dirZ", "fill", "replace", "shell", "falloff", "spread"):
            add("Java WindRegionForm 有 %s" % field, ('"%s"' % field) in t)
        add("Java WindRegionForm 双图标", "BOX_ICON" in t and "SPHERE_ICON" in t and
            "this.box.get() ? BOX_ICON : SPHERE_ICON" in t)
        add("Java 尺寸交给 transform.scale", "BASE_HALF" in t and "halfX" not in t)
        add("Java 风向默认 0（放下不自己吹）", '"dirX", 0.0F' in t and '"dirZ", 0.0F' in t)
    elif label == "GuideRenderer":
        add("Java 风区线框禁用 fillBoxTo", "fillBoxTo(" not in t)
        add("Java 箭头不靠翻轴常量", "MODEL_X" not in t and "MODEL_Z" not in t)
        add("Java 风区线框颜色 (0.75,0.95,0.55)", "0.75F, 0.95F, 0.55F" in t)
    elif label == "FormRenderer":
        add("Java 风区渲染器禁用 fillBoxTo", "fillBoxTo(" not in t)
        add("Java 风区渲染器 defer/flush", "WindSphereGuideOverlay.defer(" in t)
    elif label == "ServerOwned":
        add("Java 客户端注册风区 form", "WindRegionForm.class" in t)
        add("Java 图标循环释放三个", "ICONS" in t and "wind_region_box.png" in t and
            "wind_region_sphere.png" in t)
    elif label == "Patcher":
        m = re.search(r"VERSION = (\d+)", t)
        add("Java Patcher.VERSION = %s" % version, bool(m) and m.group(1) == version,
            "实际 %s" % (m.group(1) if m else "?"))

# jar 内实际内容（仓库里没有 mods/ 就跳过 —— 那是本机产物）
if os.path.isfile(JAR):
    with zipfile.ZipFile(JAR) as z:
        names = z.namelist()

        for label, name in (("Complementary", "complementary.gw"), ("IterationRP", "iterationrp.gw")):
            t = z.read("assets/grasswave/patches/" + name).decode("utf-8")
            add("jar 内 %s 是 v%s" % (label, version), ("@version %s" % version) in t)
            add("jar 内 %s 有 Spd" % label, "wave1Spd" in t)
            add("jar 内 %s 有软膝幅度" % label, "GW_PUSH_CAP * mag" in t)
            add("jar 内 %s 有风区 uniform" % label,
                all(("uniform float " + n + ";") in t for n in REGION_UNIFORMS[:13]))

        for icon in ("wind_region_box.png", "wind_region_sphere.png", "wind_sphere.png"):
            add("jar 内含图标 %s" % icon, ("assets/grasswave/textures/icons/" + icon) in names)

        add("jar 内含 RegionRegistry.class", "com/grasswave/wave/RegionRegistry.class" in names)
        add("jar 内含风区渲染器", "com/grasswave/client/render/WindRegionGuideRenderer.class" in names)
        cls = z.read("com/grasswave/wave/WaveRegistry.class")
        add("jar 内含新 WaveRegistry.class", b"getSPD" in cls)
        add("jar 内含新 Mixin.class", b"Spd" in z.read("com/grasswave/mixin/CustomUniformsBuilderMixin.class"))
        add("jar 内含 GuideGlState.class", "com/grasswave/client/render/GuideGlState.class" in names)
        add("jar refmap 没退化成默认名",
            "grasswave-refmap.json" in names)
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
