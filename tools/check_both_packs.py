# -*- coding: utf-8 -*-
"""检查 IRP 和 Complementary 两份补丁、Java 源码与构建 jar 是否同步。

    python tools/check_both_packs.py
"""
import io
import os
import re
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
PATCHES = os.path.join(ROOT, "src", "main", "resources", "assets", "grasswave", "patches")
JAVA_SRC = os.path.join(ROOT, "src", "main", "java", "com", "grasswave")
GRADLE_PROPS = os.path.join(ROOT, "gradle.properties")
FABRIC_JSON = os.path.join(ROOT, "src", "main", "resources", "fabric.mod.json")
MOD_ICON = os.path.join(ROOT, "src", "main", "resources", "assets", "grasswave", "icon.png")

_MODS = (os.environ.get("GRASSWAVE_MODS") or "").strip().strip('"').strip("'")
JAR_NAME = "grasswave-1.1.4.jar"
JAR = (os.path.join(_MODS, JAR_NAME) if _MODS and os.path.isdir(_MODS)
       else os.path.join(ROOT, "build", "libs", JAR_NAME))

GW = {
    "Complementary": os.path.join(PATCHES, "complementary.gw"),
    "IterationRP": os.path.join(PATCHES, "iterationrp.gw"),
}
JAVA = {
    "WaveRegistry": os.path.join(JAVA_SRC, "wave", "WaveRegistry.java"),
    "RegionRegistry": os.path.join(JAVA_SRC, "wave", "RegionRegistry.java"),
    "Mixin": os.path.join(JAVA_SRC, "mixin", "CustomUniformsBuilderMixin.java"),
    "Collector": os.path.join(JAVA_SRC, "client", "wave", "FilmWindCollector.java"),
    "FormWorldCache": os.path.join(JAVA_SRC, "client", "wave", "FormWorldCache.java"),
    "Patcher": os.path.join(JAVA_SRC, "client", "patch", "Patcher.java"),
    "PatcherUI": os.path.join(JAVA_SRC, "client", "ui", "UIPatcherSection.java"),
    "RegionForm": os.path.join(JAVA_SRC, "form", "WindRegionForm.java"),
    "SphereForm": os.path.join(JAVA_SRC, "form", "WindSphereForm.java"),
    "GuideRenderer": os.path.join(JAVA_SRC, "client", "render", "WindRegionGuideRenderer.java"),
    "Client": os.path.join(JAVA_SRC, "GrassWaveClient.java"),
}

PACKED_SPHERE_UNIFORMS = [f"wave{i}{s}" for i in range(1, 9) for s in ("A", "B")]
PACKED_REGION_UNIFORMS = [f"rg{i}{s}" for i in range(1, 5) for s in ("Pos", "Half", "Dir", "Rot", "Ext", "Vel")]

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
mod_ver = re.search(r"mod_version=([\d.]+)", read(GRADLE_PROPS)).group(1)
add("模组版本是 1.1.4", mod_ver == "1.1.4", "实际 %s" % mod_ver)
add("fabric.mod.json 已声明 icon 且文件存在",
    '"icon": "assets/grasswave/icon.png"' in read(FABRIC_JSON) and os.path.isfile(MOD_ICON))

for label, path in GW.items():
    t = read(path)

    add("%s @version %s" % (label, version), ("@version %s" % version) in t)
    add(label + " 全局风精简为 5 参数 (YAW/PITCH/STRENGTH/GUST/GUST_FREQ)",
        all(f"#define {k} " in t for k in (
            "WIND_YAW", "WIND_PITCH", "WIND_STRENGTH", "WIND_GUST", "WIND_GUST_FREQ"
        )))
    add(label + " 已彻底移除 WIND_BEND_DIP / WIND_GUST_LEN / WIND_GUST_SPEED",
        all(k not in t for k in ("WIND_BEND_DIP", "WIND_GUST_LEN", "WIND_GUST_SPEED", "BendDip", "waveDip", "rgDip")))
    add(label + " 全局阵风默认 0.0 无效果",
        "#define WIND_GUST 0.0" in t and "if (gustAmp <= 1e-5) return 1.0;" in t)
    add(label + " WIND_STRENGTH 支持正负双向",
        "if (abs(WIND_STRENGTH) < 1e-5) return vec3(0.0);" in t)
    add(label + " 已删除旧 WIND_DIR_X/Y/Z",
        "WIND_DIR_X" not in t and "WIND_DIR_Y" not in t and "WIND_DIR_Z" not in t)
    add(label + " 打包 vec4 风球 uniform 齐全 (16 vec4 + count)",
        all(f"uniform vec4 {u};" in t for u in PACKED_SPHERE_UNIFORMS) and "uniform float waveCount;" in t)
    add(label + " 打包 vec4 风箱 uniform 齐全 (24 vec4 + count)",
        all(f"uniform vec4 {u};" in t for u in PACKED_REGION_UNIFORMS) and "uniform float regionCount;" in t)
    add(label + " 二阶欠阻尼弹簧阵风波 (GrassWaveGust)",
        "float GrassWaveGust(vec2 posXZ, vec2 dirXZ, float gustAmp, float gustFreq, float time)" in t
        and "0.4250 * cos(2.0 * ph - 3.1380)" in t)
    add(label + " 风箱平滑边界 + 定向尾流 + 离箱回弹",
        "1.0 - smoothstep(0.0, 1.0, u)" in t
        and "float GrassWaveWakeS(" in t
        and "float GrassWaveWakeEval(" in t)
    add(label + " 统一合风场 + 真替换（无双重叠加/无 0.76 缩水）",
        "vec3 GrassWaveNetWind(vec3 rawGlobal)" in t
        and "GW_REGION_WIND_SCALE" not in t
        and "vrep += dvEff * occ;" in t
        and "fadd += dvEff * profPush;" in t)
    add(label + " 替换模式使用 atan SLERP 且多箱重叠按 occRep 归一化",
        "atan(crossZ, d)" in t and "if (occRep > 1e-5)" in t and "vrep /= occRep;" in t)
    add(label + " 统一垂直抬升倍率 0.25",
        "LIFT_SCALE" in t and "0.25" in t)
    add(label + " 未旋转风箱跳过四元数叉乘", "if (rot.w < 0.99999)" in t)
    add(label + " 负 spread 盒外归零", "if (fill > 0.5 && k < 0.0)" in t and ": 0.0;" in t)

    if label == "Complementary":
        body = func_body(t, "GrassWaveApply")
        code = re.sub(r"/\*.*?\*/", "", body, flags=re.S)
        add(label + " GrassWaveApply 无风源早退且单次合位移下沉",
            "if (waveCount < 0.5 && regionCount < 0.5 && gLen < 1e-5) return wave;" in code
            and "length(totalPushXZ) * GW_DIP" in code
            and "ApplyWindToWave" not in t)
        add(label + " 风箱采样下沉至草/叶分支（跳过水/岩浆）",
            "void DoWave(inout vec3 playerPos, int mat)" not in t and t.count("GrassWavePrepareRegion(gwPos") == 2)
    else:
        add(label + " 每顶点缓存合风场且单次梳风/单次下沉",
            "void GrassWavePrepareWind(vec3 worldPos)" in t
            and t.count("GrassWavePrepareWind(") == 3
            and "GrassWaveComb" not in t
            and "length(totalPushXZ) * WIND_DIP" in t)

for label, path in JAVA.items():
    t = read(path)

    if label == "FormWorldCache":
        add("Java FormWorldCache 不原地 conjugate", ".conjugate()" not in t and "transformInverse(" in t)
        add("Java FormWorldCache 负缩放 det<0 修正", ".cross(cy).dot(cz) < 0.0F" in t)
        add("Java FormWorldCache 无多余 WorldRenderEvents 捕获", "captureView" not in t)
    elif label == "WaveRegistry":
        add("Java WaveRegistry vec4 打包 + fade() 且无 bendDip",
            "getA(int i)" in t and "getB(int i)" in t and "S[i] * f" in t and "bendDip" not in t)
    elif label == "RegionRegistry":
        add("Java RegionRegistry vec4 打包 + 独立淡出 + getVel() 淡出权重 + clear()",
            "getPos(int i)" in t and "getExt(int i)" in t and "getVel(int i)" in t
            and "FADE_SCALE[i] * fade()" in t and "public static void clear()" in t and "leaving" in t)
    elif label == "Mixin":
        add("Java CustomUniformsBuilderMixin 42 个 vec4 打包 uniform",
            "Float4VectorCachedUniform" in t and "42 uniforms" in t and "rg\" + n + \"Vel" in t)
    elif label == "Collector":
        add("Java Collector PROBES 用 WeakHashMap", "new WeakHashMap<>()" in t)
        add("Java Collector 出屏兜底传相机坐标", "computeFallbackPose(entity, form, delta, camX, camY, camZ)" in t)
        add("Java Collector 传递 gust/gustFreq/exitFade/exitRebound",
            "region.gust.get()" in t and "region.gustFreq.get()" in t
            and "region.exitFade.get()" in t and "region.exitRebound.get()" in t)
    elif label == "RegionForm":
        for field in ("box", "windYaw", "windPitch", "windStrength", "localDir", "fill", "replace", "shell", "falloff", "spread", "gust", "gustFreq", "exitFade", "exitRebound"):
            add("Java WindRegionForm 有 %s" % field, ('"%s"' % field) in t)
        add("Java WindRegionForm 已移除旧字段及冲突名",
            all(('"%s"' % k) not in t for k in ("yaw", "pitch", "dirX", "bendDip", "gustLen", "gustSpeed")))
    elif label == "SphereForm":
        add("Java WindSphereForm 已移除 bendDip", '"bendDip"' not in t)
    elif label == "GuideRenderer":
        add("Java GuideRenderer 不篡改渲染栈矩阵", "identity()" not in t and "fillBoxTo(" not in t)
    elif label == "Patcher":
        add("Java Patcher.VERSION = %s" % version, ("VERSION = " + version) in t)
        add("Java Patcher 支持检测过期副本", "listOutdatedCopies()" in t)
        add("Java Patcher unzip 剥离单层根目录", "detectSingleWrapperPrefix(" in t)
    elif label == "PatcherUI":
        add("Java UIPatcherSection 标注版本不匹配需重打", "listOutdatedCopies()" in t and "版本不匹配" in t)
    elif label == "Client":
        add("Java GrassWaveClient 无多余 WorldRenderEvents.START", "WorldRenderEvents" not in t)

if os.path.isfile(JAR):
    with zipfile.ZipFile(JAR) as z:
        names = z.namelist()
        for label, name in (("Complementary", "complementary.gw"), ("IterationRP", "iterationrp.gw")):
            t = z.read("assets/grasswave/patches/" + name).decode("utf-8")
            add("jar 内 %s 是 v%s" % (label, version), ("@version %s" % version) in t)
        add("jar 内含 Mod 图标 icon.png", "assets/grasswave/icon.png" in names)
        add("jar refmap 没退化成默认名", "grasswave-refmap.json" in names)
else:
    print("(skip) 找不到 %s —— 只检查源码，跳过 jar 内检查" % JAR)
    print()

bad = 0
for name, ok, detail in checks:
    if not ok:
        bad += 1
    print("%s  %-56s %s" % ("OK  " if ok else "FAIL", name, detail))

print()
print("共 %d 项，失败 %d 项" % (len(checks), bad))
raise SystemExit(1 if bad else 0)
