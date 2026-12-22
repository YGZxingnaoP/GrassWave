# -*- coding: utf-8 -*-
"""从共享 GLSL 模板同步生成 complementary.gw 与 iterationrp.gw（强制 LF 换行）。

用法：
    python tools/gen_patches.py
"""
import os

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
PATCH_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "grasswave", "patches")

VERSION = 45

YAW_VALS = " ".join(f"{v:.1f}" for v in range(-360, 362, 2))
PITCH_VALS = " ".join(f"{v:.1f}" for v in range(-90, 91, 1))
STR_VALS = " ".join(f"{v / 10:.1f}" for v in range(-100, 101))
GUST_VALS = " ".join(f"{v / 20:.2f}" for v in range(0, 41))
GUST_FREQ_VALS = " ".join(f"{v / 10:.1f}" for v in range(1, 51))

WIND_DEFINES = (
    "    // GrassWave：全局风向与阻尼行进阵风波浪（BBS 光影曲线可调）。默认 0.0 时完全等于原包。\n"
    f"    #define WIND_YAW 0.0 //[{YAW_VALS}]\n"
    f"    #define WIND_PITCH 0.0 //[{PITCH_VALS}]\n"
    f"    #define WIND_STRENGTH 0.0 //[{STR_VALS}]\n"
    f"    #define WIND_GUST 0.0 //[{GUST_VALS}]\n"
    f"    #define WIND_GUST_FREQ 1.0 //[{GUST_FREQ_VALS}]"
)

UNIFORMS = """uniform float waveCount;
uniform vec4 wave1A; uniform vec4 wave1B;
uniform vec4 wave2A; uniform vec4 wave2B;
uniform vec4 wave3A; uniform vec4 wave3B;
uniform vec4 wave4A; uniform vec4 wave4B;
uniform vec4 wave5A; uniform vec4 wave5B;
uniform vec4 wave6A; uniform vec4 wave6B;
uniform vec4 wave7A; uniform vec4 wave7B;
uniform vec4 wave8A; uniform vec4 wave8B;

uniform float regionCount;
uniform vec4 rg1Pos; uniform vec4 rg1Half; uniform vec4 rg1Dir; uniform vec4 rg1Rot; uniform vec4 rg1Ext; uniform vec4 rg1Vel;
uniform vec4 rg2Pos; uniform vec4 rg2Half; uniform vec4 rg2Dir; uniform vec4 rg2Rot; uniform vec4 rg2Ext; uniform vec4 rg2Vel;
uniform vec4 rg3Pos; uniform vec4 rg3Half; uniform vec4 rg3Dir; uniform vec4 rg3Rot; uniform vec4 rg3Ext; uniform vec4 rg3Vel;
uniform vec4 rg4Pos; uniform vec4 rg4Half; uniform vec4 rg4Dir; uniform vec4 rg4Rot; uniform vec4 rg4Ext; uniform vec4 rg4Vel;"""

SHARED_WAVE_CORE = """/* 二阶欠阻尼弹簧行进阵风波（仅幅度 + 频率 2 个参数，gustAmp == 0 时零效果零开销）：
   主波平滑推倒 → 惯性回弹越过基线 → 阻尼震荡衰减归位（C∞ 连续，无硬截断无鬼畜）。 */
float GrassWaveGust(vec2 posXZ, vec2 dirXZ, float gustAmp, float gustFreq, float time) {
    if (gustAmp <= 1e-5) return 1.0;

    float freq = max(gustFreq, 0.05);
    float wt = 1.131 * freq;
    float k  = 0.3491 * sqrt(freq);

    vec2 D = dirXZ;
    vec2 P = vec2(-D.y, D.x);

    float s = dot(posXZ, D);
    float c = dot(posXZ, P);

    /* 极缓慢的侧向波前微曲，打破平行条纹同时保持单株草的平滑阻尼摆动 */
    float warp = sin(c * k * 0.35 + s * k * 0.10 - wt * time * 0.12) * 1.1;
    float ph = wt * time - k * s + warp;

    /* 二阶欠阻尼弹簧 (wn=2.4, zeta=0.22) 对平滑阵风脉冲的稳态 4 阶谐波响应 */
    float w = 0.1434
            + 0.3114 * cos(ph - 1.3493)
            + 0.4250 * cos(2.0 * ph - 3.1380)
            + 0.1606 * cos(3.0 * ph + 0.5228)
            + 0.0302 * cos(4.0 * ph - 0.9911);

    return 1.0 + gustAmp * 0.90 * w;
}

vec3 GrassWaveOne(vec3 p, vec3 c, float r, float s, float e, float t, float spd) {
    if (r <= 0.001 || abs(s) < 1e-6) return vec3(0.0);

    vec3 d = p - c;
    float dist = length(d);

    if (dist < 1e-5) return vec3(0.0);

    float shell = (t > 0.001) ? t : GW_SHELL;
    float dd    = dist / max(r, 1e-4) - 1.0;

    float L = clamp(spd * GW_TAU / max(r, 1e-4), shell, GW_TAIL_MAX);

    float u    = abs(dd) / L;
    float band = exp(-3.0 * u) * max(0.0, 1.0 - u * u);

    if (band <= 0.0) return vec3(0.0);

    float infl = pow(band, max(e, 0.5));

    return (d / dist) * (s * infl);
}

vec3 GrassWaveForce(vec3 p) {
    vec3 f = vec3(0.0);

    if (waveCount < 0.5) return f;

    f += GrassWaveOne(p, wave1A.xyz, wave1A.w, wave1B.x, wave1B.y, wave1B.z, wave1B.w);
    if (waveCount > 1.5) f += GrassWaveOne(p, wave2A.xyz, wave2A.w, wave2B.x, wave2B.y, wave2B.z, wave2B.w);
    if (waveCount > 2.5) f += GrassWaveOne(p, wave3A.xyz, wave3A.w, wave3B.x, wave3B.y, wave3B.z, wave3B.w);
    if (waveCount > 3.5) f += GrassWaveOne(p, wave4A.xyz, wave4A.w, wave4B.x, wave4B.y, wave4B.z, wave4B.w);
    if (waveCount > 4.5) f += GrassWaveOne(p, wave5A.xyz, wave5A.w, wave5B.x, wave5B.y, wave5B.z, wave5B.w);
    if (waveCount > 5.5) f += GrassWaveOne(p, wave6A.xyz, wave6A.w, wave6B.x, wave6B.y, wave6B.z, wave6B.w);
    if (waveCount > 6.5) f += GrassWaveOne(p, wave7A.xyz, wave7A.w, wave7B.x, wave7B.y, wave7B.z, wave7B.w);
    if (waveCount > 7.5) f += GrassWaveOne(p, wave8A.xyz, wave8A.w, wave8B.x, wave8B.y, wave8B.z, wave8B.w);

    return f;
}

vec3 GrassWaveRegionSamplePos(vec3 worldPos, float baseY) {
    vec3 p = worldPos - cameraPosition;

    p.y = baseY + 0.5 - cameraPosition.y;

    return p;
}

/* 风箱静态空间权重：使用起止导数均为 0 的平滑 S 曲线，消除边界折角与断崖弹回 */
float GrassWaveRegionProf(vec3 q, float box, float fill, float W, float k, float e) {
    float ddRaw = (box > 0.5)
        ? (max(max(abs(q.x), abs(q.y)), abs(q.z)) - 1.0)
        : (length(q) - 1.0);

    float dd   = (fill > 0.5) ? max(ddRaw, 0.0) : ddRaw;
    float u    = clamp(abs(dd) / W, 0.0, 1.0);
    float band = 1.0 - smoothstep(0.0, 1.0, u);

    float maskIn = 1.0;
    if (fill > 0.5 && k < 0.0) {
        maskIn = (ddRaw < 0.0) ? smoothstep(0.0, min(1.0, -k), clamp(-ddRaw, 0.0, 1.0)) : 0.0;
    }

    return (band > 1e-6) ? pow(band, max(e, 0.5)) * maskIn : 0.0;
}

/* 计算顶点沿风箱运动反方向回溯 s ∈ [0, 1] 与风箱的最近退出时刻；风箱前方恒返回 0 */
float GrassWaveWakeS(vec3 q, vec3 w, float box) {
    float ww = dot(w, w);
    if (ww <= 1e-6) return 0.0;

    if (box > 0.5) {
        float tEnter = -1e9;
        float tExit  =  1e9;
        float wEnter =  0.0;
        float wExit  =  0.0;

        if (abs(w.x) > 1e-6) {
            float ax = (-1.0 - q.x) / w.x;
            float bx = ( 1.0 - q.x) / w.x;
            float t0 = min(ax, bx);
            float t1 = max(ax, bx);
            if (t0 > tEnter) { tEnter = t0; wEnter = abs(w.x); }
            if (t1 < tExit)  { tExit  = t1; wExit  = abs(w.x); }
        }
        if (abs(w.y) > 1e-6) {
            float ay = (-1.0 - q.y) / w.y;
            float by = ( 1.0 - q.y) / w.y;
            float t0 = min(ay, by);
            float t1 = max(ay, by);
            if (t0 > tEnter) { tEnter = t0; wEnter = abs(w.y); }
            if (t1 < tExit)  { tExit  = t1; wExit  = abs(w.y); }
        }
        if (abs(w.z) > 1e-6) {
            float az = (-1.0 - q.z) / w.z;
            float bz = ( 1.0 - q.z) / w.z;
            float t0 = min(az, bz);
            float t1 = max(az, bz);
            if (t0 > tEnter) { tEnter = t0; wEnter = abs(w.z); }
            if (t1 < tExit)  { tExit  = t1; wExit  = abs(w.z); }
        }

        float s = (tEnter <= tExit)
            ? tEnter
            : ((wEnter * tEnter + wExit * tExit) / max(wEnter + wExit, 1e-6));
        return clamp(s, 0.0, 1.0);
    }

    float c = dot(q, q) - 1.0;
    float b = dot(q, w);
    if (c <= 0.0 || b >= 0.0) return 0.0;

    float disc = b * b - ww * c;
    float s = (disc >= 0.0) ? ((-b - sqrt(disc)) / ww) : (-b / ww);
    return clamp(s, 0.0, 1.0);
}

/* 评估回溯时刻 s 的离箱恢复权重：rebound == 0 时临界阻尼纯平滑归位，> 0 时欠阻尼弹簧回弹 */
float GrassWaveWakeEval(vec3 q, vec3 w, float s, float box, float fill, float W, float k, float e,
                        float rebound, out float envOut) {
    float profPast = GrassWaveRegionProf(q + s * w, box, fill, W, k, e);

    if (profPast <= 1e-5) {
        envOut = 0.0;
        return 0.0;
    }

    float win = 1.0 - s * s;
    win *= win;

    float decay = exp(-2.4 * s) * win;
    float mono  = decay * (1.0 + 2.4 * s);

    envOut = profPast * mono;

    if (rebound <= 1e-5) return envOut;

    float om = 9.424778 * rebound;
    return profPast * decay * (cos(om * s) + (2.4 / om) * sin(om * s));
}

void GrassWaveRegionAdd(vec3 p, vec4 posM, vec4 halfS, vec4 dirE, vec4 rot, vec4 ext, vec4 vel,
                        inout vec3 fadd, inout vec3 vrep, inout float occRep) {
    vec3 h = halfS.xyz;
    float fadeW = vel.w;
    if (h.x <= 0.001 || abs(fadeW) <= 1e-5) return;

    vec3 c = posM.xyz;
    float m = posM.w;
    float s = halfS.w;
    vec3 dv = dirE.xyz;
    float e = dirE.w;
    float t = ext.x;
    float rebound = ext.w;

    float box     = mod(m, 2.0);
    float fill    = mod(floor(m * 0.5), 2.0);
    float replace = mod(floor(m * 0.25), 2.0);

    vec3 d = p - c;
    vec3 l = d;
    if (rot.w < 0.99999) {
        vec3 iq = -rot.xyz;
        l = d + 2.0 * cross(iq, cross(iq, d) + rot.w * d);
    }
    vec3 q = l / h;

    float T       = max(t, 1e-3);
    float halfRef = min(h.x, min(h.y, h.z));
    float k       = s / max(halfRef, 1e-3);
    float W       = T + max(k, 0.0);

    float prof = GrassWaveRegionProf(q, box, fill, W, k, e);
    float profPush = prof;
    float occ = prof;

    /* 移动风箱定向尾流（仅在风箱身后生效，前方草不受影响；静止或 exitFade == 0 时零开销） */
    vec3 w = vel.xyz;
    float ww = dot(w, w);
    if (ww > 1e-6 && prof < 0.9999) {
        float effRebound = (replace > 0.5) ? 0.0 : rebound;
        float wakeEnv = 0.0;
        float wakeSigned = 0.0;

        float s1 = GrassWaveWakeS(q, w, box);
        if (s1 > 1e-5 && s1 < 0.99999) {
            wakeSigned = GrassWaveWakeEval(q, w, s1, box, fill, W, k, e, effRebound, wakeEnv);
        }

        if (box > 0.5) {
            vec3 e0 = clamp(q, vec3(-1.0), vec3(1.0)) - q;
            float s2 = clamp(dot(e0, w) / ww, 0.0, 1.0);
            if (s2 > 1e-5 && s2 < 0.99999 && abs(s2 - s1) > 1e-3) {
                float env2 = 0.0;
                float val2 = GrassWaveWakeEval(q, w, s2, box, fill, W, k, e, effRebound, env2);
                if (env2 > wakeEnv) {
                    wakeEnv = env2;
                    wakeSigned = val2;
                }
            }
        }

        if (wakeEnv > 1e-5) {
            profPush = (wakeSigned >= 0.0)
                ? max(prof, wakeSigned)
                : (prof + wakeSigned * (1.0 - prof));
            occ = max(occ, wakeEnv);
        }
    }

    profPush *= fadeW;
    occ *= clamp(fadeW, 0.0, 1.0);

    /* 沿风箱风向阻尼行进阵风（锚定风箱相对坐标 d.xz，ext.y == 0 时零开销） */
    vec3 dvEff = dv;
    if (ext.y > 1e-5 && ((replace > 0.5) ? (occ > 1e-5) : (profPush > 1e-5))) {
        float dLen = length(dv.xz);
        if (dLen > 1e-5) {
            dvEff.xz *= GrassWaveGust(d.xz, dv.xz / dLen, ext.y, ext.z, frameTimeCounter);
        }
    }

    if (replace > 0.5) {
        occRep += occ;
        vrep += dvEff * occ;
    } else {
        fadd += dvEff * profPush;
    }
}

vec3  gwRgFadd     = vec3(0.0);
vec3  gwRgVrep     = vec3(0.0);
float gwRgTakeOver = 0.0;

void GrassWaveRegionAccum(vec3 p, out vec3 fadd, out vec3 vrep, out float takeOver) {
    fadd = vec3(0.0);
    vrep = vec3(0.0);
    takeOver = 0.0;

    if (regionCount < 0.5) return;

    float occRep = 0.0;

    if (rg1Half.x > 0.001) GrassWaveRegionAdd(p, rg1Pos, rg1Half, rg1Dir, rg1Rot, rg1Ext, rg1Vel, fadd, vrep, occRep);
    if (GW_REGION_COUNT > 1 && rg2Half.x > 0.001) GrassWaveRegionAdd(p, rg2Pos, rg2Half, rg2Dir, rg2Rot, rg2Ext, rg2Vel, fadd, vrep, occRep);
    if (GW_REGION_COUNT > 2 && rg3Half.x > 0.001) GrassWaveRegionAdd(p, rg3Pos, rg3Half, rg3Dir, rg3Rot, rg3Ext, rg3Vel, fadd, vrep, occRep);
    if (GW_REGION_COUNT > 3 && rg4Half.x > 0.001) GrassWaveRegionAdd(p, rg4Pos, rg4Half, rg4Dir, rg4Rot, rg4Ext, rg4Vel, fadd, vrep, occRep);

    if (occRep > 1e-5) {
        vrep /= occRep;
        takeOver = clamp(occRep, 0.0, 1.0);
    }
}

void GrassWavePrepareRegion(vec3 worldPos, float baseY) {
    if (regionCount < 0.5) {
        gwRgFadd = vec3(0.0);
        gwRgVrep = vec3(0.0);
        gwRgTakeOver = 0.0;
        return;
    }

    GrassWaveRegionAccum(GrassWaveRegionSamplePos(worldPos, baseY), gwRgFadd, gwRgVrep, gwRgTakeOver);
}

/* 替换模式（真·局部替换）：按 takeOver 把全局风平滑替换为风箱风场；
   双方均有水平风时走水平 XZ 平面 atan SLERP（180° 反向绕弧不经零点死区）；
   风箱强度为 0 时充当避风罩，把箱内全局风平滑归零。 */
vec3 GrassWaveWind(vec3 raw) {
    if (gwRgTakeOver <= 1e-5) return raw;

    float t = gwRgTakeOver;
    vec3 target = gwRgVrep;

    vec2 hRaw = raw.xz;
    vec2 hTgt = target.xz;
    float rLen = length(hRaw);
    float tLen = length(hTgt);

    if (rLen > 1e-4 && tLen > 1e-4) {
        vec2 a = hRaw / rLen;
        vec2 b = hTgt / tLen;
        float d = clamp(dot(a, b), -1.0, 1.0);
        float crossZ = a.x * b.y - a.y * b.x;
        float ang = (abs(crossZ) < 1e-5 && d < 0.0) ? 3.14159265 : atan(crossZ, d);
        float rotAng = ang * t;
        float cs = cos(rotAng);
        float sn = sin(rotAng);
        vec2 hDir = vec2(a.x * cs - a.y * sn, a.x * sn + a.y * cs);
        float hMag = mix(rLen, tLen, t);

        return vec3(hDir.x * hMag, mix(raw.y, target.y, t), hDir.y * hMag);
    }

    return mix(raw, target, t);
}

/* 统一合风场：先用替换风箱平滑接管全局风，再线性叠加所有叠加模式风箱 */
vec3 GrassWaveNetWind(vec3 rawGlobal) {
    return GrassWaveWind(rawGlobal) + gwRgFadd;
}"""

COMP_GW = f"""@target Complementary
@name Complementary
@minpack r5.5+
@tested r5.9.3 / r5.8.1
@version {VERSION}

@file shaders/lib/misc/windControl.glsl
<<<
/* WindControl — 极坐标全局风向（Complementary 公共包版 v{VERSION}） */

#ifndef INCLUDE_WIND_CONTROL
#define INCLUDE_WIND_CONTROL

#define WIND_CROSS_SCALE 0.35

vec3 GetWindRaw() {{
    if (abs(WIND_STRENGTH) < 1e-5) return vec3(0.0);

    float yr = radians(WIND_YAW);
    float pr = radians(WIND_PITCH);
    float cp = cos(pr);

    return vec3(-sin(yr) * cp, sin(pr), cos(yr) * cp) * WIND_STRENGTH;
}}

#endif
>>>

@file shaders/lib/misc/grasswave.glsl
<<<
#ifndef INCLUDE_GRASSWAVE_C
#define INCLUDE_GRASSWAVE_C

{UNIFORMS}

#define GW_SHELL       0.30
#define GW_TAU         0.35
#define GW_TAIL_MAX    1.00
#define GW_DIP         0.10
#define GW_PUSH_CAP    1.60
#define GW_REGION_LEAN 0.50
#define GW_LIFT_SCALE  0.25
#define GW_REGION_COUNT 4

{SHARED_WAVE_CORE}

/* 统一合风场应用：在纯原版摆动 wave 上一次性完成梳风、水平倒伏、垂直抬升与合位移下沉 */
vec3 GrassWaveApply(vec3 wave, vec3 worldPos, float leanScale, float skyFade) {{
    vec3 rawGlobal = GetWindRaw() * skyFade;
    float gLen = length(rawGlobal);

    if (waveCount < 0.5 && regionCount < 0.5 && gLen < 1e-5) return wave;

    float gHLen = length(rawGlobal.xz);
    if (gHLen > 1e-4 && WIND_GUST > 1e-5) {{
        rawGlobal.xz *= GrassWaveGust(worldPos.xz, rawGlobal.xz / gHLen, WIND_GUST, WIND_GUST_FREQ, frameTimeCounter);
    }}

    vec3 netWind = GrassWaveNetWind(rawGlobal);
    float hNet = length(netWind.xz);

    if (hNet > 1e-4) {{
        vec2 D = netWind.xz / hNet;
        vec2 P = vec2(-D.y, D.x);

        float along = dot(wave.xz, D);
        float cross = dot(wave.xz, P);
        vec2 combed = D * along + P * (cross * WIND_CROSS_SCALE);

        wave.xz = mix(wave.xz, combed, min(hNet, 1.0));
    }}

    vec3 pushSp = vec3(0.0);
    if (waveCount > 0.5) {{
        vec3 p = worldPos - cameraPosition;
        vec3 fSp = GrassWaveForce(p);
        float hlSp = length(fSp.xz);

        if (hlSp > 1e-5) {{
            float mag = GW_REGION_LEAN * leanScale * hlSp;
            float amp = GW_PUSH_CAP * mag / (GW_PUSH_CAP + max(mag, 0.0));

            pushSp = (fSp / hlSp) * amp;
        }}
    }}

    vec2 netLean = netWind.xz * (GW_REGION_LEAN * leanScale);
    vec2 totalPushXZ = netLean + pushSp.xz;

    wave.xz += totalPushXZ;
    wave.y  += netWind.y * (GW_LIFT_SCALE * leanScale) - length(totalPushXZ) * GW_DIP;

    return wave;
}}

#endif
>>>



@swap shaders/lib/common.glsl
<<<
    #define WAVING_I_RAIN_MULT 100 //[25 50 75 100 125 150 175 200]
>>>
<<<
    #define WAVING_I_RAIN_MULT 100 //[25 50 75 100 125 150 175 200]

{WIND_DEFINES}
>>>

@swap shaders/lib/materials/materialMethods/wavingBlocks.glsl
<<<
vec3 GetRawWave(in vec3 pos, float wind) {{
>>>
<<<
#include "/lib/misc/windControl.glsl"
#include "/lib/misc/grasswave.glsl"

#define FOLIAGE_UPPER_STRETCH 1.0

vec3 GetRawWave(in vec3 pos, float wind) {{
>>>

@swap shaders/lib/materials/materialMethods/wavingBlocks.glsl
<<<
    wave.z = wave.z * 8.0 + wave.y * 4.0;
>>>
<<<
    wave.z = wave.z * 8.0 + wave.y * 4.0;

    vec3 gwPos = playerPos.xyz + cameraPosition.xyz;
    GrassWavePrepareRegion(gwPos, floor(gwPos.y - 0.5));
    float gwLeanScale = 1.0;
>>>

@swap shaders/lib/materials/materialMethods/wavingBlocks.glsl
<<<
    wave *= 1.0 - inSnowy; // Leaves with snow on top look wrong
>>>
<<<
    wave *= 1.0 - inSnowy; // Leaves with snow on top look wrong

    vec3 gwPos = playerPos.xyz + cameraPosition.xyz;
    GrassWavePrepareRegion(gwPos, floor(gwPos.y - 0.5));
    float gwLeanScale = 0.8 * (1.0 - inSnowy);
>>>

@swap-optional shaders/lib/materials/materialMethods/wavingBlocks.glsl
<<<
            else if (mat == 10021) {{ // Upper Layer Foliage
                DoWave_Foliage(playerPos.xyz, worldPos, 1.0);
>>>
<<<
            else if (mat == 10021) {{ // Upper Layer Foliage
                DoWave_Foliage(playerPos.xyz, worldPos, 1.0 + step(gl_MultiTexCoord0.t, mc_midTexCoord.t) * FOLIAGE_UPPER_STRETCH);
>>>

@swap shaders/lib/materials/materialMethods/wavingBlocks.glsl
<<<
    playerPos.xyz += wave * waveMult;
>>>
<<<
    #ifdef NO_WAVING_INDOORS
        float gwSkyFade = clamp((lmCoord.y - 0.87) * 10.0, 0.0, 1.0);
    #else
        float gwSkyFade = 1.0;
    #endif
    wave = GrassWaveApply(wave, gwPos, gwLeanScale, gwSkyFade);

    playerPos.xyz += wave * waveMult;
>>>

@swap-nolf shaders/shaders.properties
<<<
    sliders=
>>>
<<<
    sliders=WIND_YAW WIND_PITCH WIND_STRENGTH WIND_GUST WIND_GUST_FREQ 
>>>

@swap shaders/lang/en_US.lang
<<<
option.WAVING_I_RAIN_MULT=§eWaving Rain Multiplier§r
>>>
<<<
option.WIND_YAW=§bWind Yaw§r
option.WIND_YAW.comment=Horizontal wind direction in degrees (-360..360, Minecraft yaw: 0=+Z South, 90=-X West, 180=-Z North, -90=+X East). Keyframe smoothly without passing through zero.
option.WIND_PITCH=§bWind Pitch§r
option.WIND_PITCH.comment=Vertical wind tilt in degrees (-90..90). Positive lifts foliage, negative presses down.
option.WIND_STRENGTH=§bWind Strength§r
option.WIND_STRENGTH.comment=Global wind strength (-10..10). 0.0 = vanilla; negative reverses direction.
option.WIND_GUST=§bWind Gust Amplitude§r
option.WIND_GUST.comment=Damped traveling gust wave amplitude (0..2). 0.0 = disabled (no effect).
option.WIND_GUST_FREQ=§bWind Gust Frequency§r
option.WIND_GUST_FREQ.comment=Frequency of damped traveling gust waves (0.1..5.0). 1.0 = smooth natural meadow wave.
option.WAVING_I_RAIN_MULT=§eWaving Rain Multiplier§r
>>>
"""

IRP_GW = f"""@target IterationRP
@name IterationRP
@minpack v0.8.26+
@version {VERSION}

@file shaders/Lib/IndividualFunctions/WindControl.glsl
<<<
/* WindControl — 极坐标全局风向 + 统一合风场每顶点缓存（IterationRP 版 v{VERSION}） */

#ifndef INCLUDE_WIND_CONTROL
#define INCLUDE_WIND_CONTROL

#define WIND_CROSS_SCALE 0.35
#define WIND_LEAN_BLOCKS 0.50
#define WIND_LEAF_SCALE  0.80
#define WIND_DIP         0.10
#define WIND_LIFT_SCALE  0.25

vec3 GetWindRaw() {{
    if (abs(WIND_STRENGTH) < 1e-5) return vec3(0.0);

    float yr = radians(WIND_YAW);
    float pr = radians(WIND_PITCH);
    float cp = cos(pr);

    return vec3(-sin(yr) * cp, sin(pr), cos(yr) * cp) * WIND_STRENGTH;
}}

vec4 WindVectorOf(vec3 raw) {{
    float len = length(raw);

    if (len < 1e-5) return vec4(0.0);

    vec3 dir = raw / len;
    vec2 h = dir.xz;
    float hlen = length(h);
    vec2 hdir = (hlen > 1e-4) ? (h / hlen) : vec2(0.0);

    return vec4(hdir, len, hlen);
}}

vec3 gwNetWind = vec3(0.0);
vec4 gwNetVec  = vec4(0.0);

void GrassWavePrepareWind(vec3 worldPos) {{
    vec3 rawGlobal = GetWindRaw();
    float gHLen = length(rawGlobal.xz);
    if (gHLen > 1e-4 && WIND_GUST > 1e-5) {{
        rawGlobal.xz *= GrassWaveGust(worldPos.xz, rawGlobal.xz / gHLen, WIND_GUST, WIND_GUST_FREQ, frameTimeCounter);
    }}

    gwNetWind = GrassWaveNetWind(rawGlobal);
    gwNetVec  = WindVectorOf(gwNetWind);
}}

vec2 FoldOffsetToWind(vec2 offset) {{
    float hLen = gwNetVec.z * gwNetVec.w;

    if (hLen <= 1e-4) return offset;

    vec2 D = gwNetVec.xy;
    vec2 P = vec2(-D.y, D.x);
    vec2 folded = D * dot(offset, D) + P * (dot(offset, P) * WIND_CROSS_SCALE);

    return mix(offset, folded, min(hLen, 1.0));
}}

float GetVanillaRainWeight() {{
    return 1.0 - min(gwNetVec.z * gwNetVec.w, 1.0);
}}

vec2 GetWindLean(float heightWeight, float fade) {{
    return gwNetWind.xz * (WIND_LEAN_BLOCKS * heightWeight * fade);
}}

vec3 GetWindSwayDir(vec3 fallbackDir) {{
    if (gwNetVec.z <= 1e-5) return fallbackDir;

    float hLen = gwNetVec.z * gwNetVec.w;
    float hBlend = min(hLen, 1.0);
    float vBlend = min(gwNetVec.z, 1.0);
    float horizScale = length(fallbackDir.xz);
    vec2 hDir = (hLen > 1e-4) ? mix(fallbackDir.xz, gwNetVec.xy * horizScale, hBlend) : fallbackDir.xz;
    float vDir = mix(fallbackDir.y, fallbackDir.y + clamp(gwNetWind.y * 0.25, -1.0, 1.0), vBlend);

    return vec3(hDir.x, vDir, hDir.y);
}}

float GetWindLift(float heightWeight, float fade) {{
    return gwNetWind.y * (WIND_LIFT_SCALE * heightWeight * fade);
}}

#endif
>>>

@file shaders/Lib/Misc/grasswave_irp.glsl
<<<
#ifndef INCLUDE_GRASSWAVE_IRP
#define INCLUDE_GRASSWAVE_IRP

{UNIFORMS}

#define GW_SHELL         0.30
#define GW_TAU           0.35
#define GW_TAIL_MAX      1.00
#define GW_IRP_PUSH_LEAN 0.50
#define GW_PUSH_CAP      1.60
#define GW_REGION_COUNT  4

{SHARED_WAVE_CORE}

vec2 GrassWavePush(vec3 worldPos, float heightWeight) {{
    if (waveCount < 0.5) return vec2(0.0);

    vec3 p = worldPos - cameraPosition;
    vec2 f = GrassWaveForce(p).xz;
    float fl = length(f);

    if (fl < 1e-5) return vec2(0.0);

    float mag = GW_IRP_PUSH_LEAN * fl;
    float amp = GW_PUSH_CAP * mag / (GW_PUSH_CAP + max(mag, 0.0));

    return (f / fl) * (amp * heightWeight);
}}

#endif
>>>


@swap shaders/Lib/Settings.glsl
<<<
  //#define WAVING_PLANTS
>>>
<<<
  #define WAVING_PLANTS
>>>

@swap shaders/Lib/Settings.glsl
<<<
//Water---------------------------------
>>>
<<<
{WIND_DEFINES}

//Water---------------------------------
>>>

@swap shaders/Lib/IndividualFunctions/WavingPlants.glsl
<<<
\t\t\t#if WAVING_RANGE < 999
\t\t\t\twindStrength *= saturate((dist - wavingRange) * (1.0 / (wavingRange * -0.25)));
\t\t\t#endif
>>>
<<<
\t\t\tfloat windFade = 1.0;
\t\t\t#if WAVING_RANGE < 999
\t\t\t\twindFade = saturate((dist - wavingRange) * (1.0 / (wavingRange * -0.25)));
\t\t\t\twindStrength *= windFade;
\t\t\t#endif
>>>

@swap shaders/Lib/IndividualFunctions/WavingPlants.glsl
<<<
void WavingPlants(inout vec4 worldPos, float lightmap){{
>>>
<<<
#include "/Lib/Misc/grasswave_irp.glsl"
#include "/Lib/IndividualFunctions/WindControl.glsl"

void WavingPlants(inout vec4 worldPos, float lightmap){{
>>>

@swap shaders/Lib/IndividualFunctions/WavingPlants.glsl
<<<
\t\t\t\tworldPos.xyz += sin(timer * (120.0 / vec3(19.0, 11.0, 17.0)) + worldPos.x * 1.2 - worldPos.z * 1.5) * vec3(1.0, 0.5, 1.0) * windStrength * rainAmp.x;
>>>
<<<
\t\t\t\tvec3 gwLeafPos = worldPos.xyz;
\t\t\t\tGrassWavePrepareRegion(gwLeafPos, floor(gwLeafPos.y - 0.5));
\t\t\t\tGrassWavePrepareWind(gwLeafPos);
\t\t\t\tworldPos.xyz += sin(timer * (120.0 / vec3(19.0, 11.0, 17.0)) + worldPos.x * 1.2 - worldPos.z * 1.5) * GetWindSwayDir(vec3(1.0, 0.5, 1.0)) * windStrength * rainAmp.x;
\t\t\t\tvec2 gwLeafLean = GetWindLean(WIND_LEAF_SCALE, windFade);
\t\t\t\tvec2 gwLeafPush = GrassWavePush(gwLeafPos, WIND_LEAF_SCALE * windFade);
\t\t\t\tvec2 gwLeafTotalXZ = gwLeafLean + gwLeafPush;
\t\t\t\tworldPos.xz += gwLeafTotalXZ;
\t\t\t\tworldPos.y  += -length(gwLeafTotalXZ) * WIND_DIP + GetWindLift(WIND_LEAF_SCALE, windFade);
>>>

@swap shaders/Lib/IndividualFunctions/WavingPlants.glsl
<<<
\t\t\t\tfloat grassWeight = step(gl_MultiTexCoord0.y, mc_midTexCoord.y);
\t\t\t\tif (mc_Entity.x == 7020.0){{
\t\t\t\t\tgrassWeight = grassWeight * 0.6;
\t\t\t\t}} else if (mc_Entity.x == 7021.0){{
\t\t\t\t\tgrassWeight = grassWeight * 0.6 + 0.6;
\t\t\t\t}}
>>>
<<<
\t\t\t\tfloat grassWeight = step(gl_MultiTexCoord0.y, mc_midTexCoord.y);
\t\t\t\tif (mc_Entity.x == 7020.0){{
\t\t\t\t\tgrassWeight = grassWeight * 0.6;
\t\t\t\t}} else if (mc_Entity.x == 7021.0){{
\t\t\t\t\tgrassWeight = grassWeight * 0.6 + 0.6;
\t\t\t\t}}

\t\t\t\tfloat heightWeight = step(gl_MultiTexCoord0.y, mc_midTexCoord.y);
\t\t\t\tfloat plantBaseY = floor(worldPos.y - 0.5);
\t\t\t\tif (mc_Entity.x == 7021.0){{
\t\t\t\t\theightWeight = 1.0 + (1.0 - step(mc_midTexCoord.y - 1e-4, gl_MultiTexCoord0.y));
\t\t\t\t}}
>>>

@swap shaders/Lib/IndividualFunctions/WavingPlants.glsl
<<<
\t\t\t\tworldPos.xz += (offset + vec2(-0.05, 0.02) * rainAmp.x) * windStrength;
\t\t\t\tworldPos.y  += (cos(max(abs(offset.x) * 2.0, abs(offset.y))) - 1.0) * windStrength;
>>>
<<<
\t\t\t\tvec3 gwSamplePos = worldPos.xyz;
\t\t\t\tGrassWavePrepareRegion(gwSamplePos, plantBaseY);
\t\t\t\tGrassWavePrepareWind(gwSamplePos);

\t\t\t\tworldPos.xz += FoldOffsetToWind(offset) * windStrength;

\t\t\t\tvec2 rainLean = vec2(-0.05, 0.02) * rainAmp.x * windStrength * GetVanillaRainWeight();
\t\t\t\tvec2 windLean = GetWindLean(heightWeight, windFade);
\t\t\t\tvec2 spherePush = GrassWavePush(gwSamplePos, heightWeight * windFade);
\t\t\t\tvec2 totalPushXZ = windLean + spherePush;
\t\t\t\tworldPos.xz += rainLean + totalPushXZ;

\t\t\t\tworldPos.y  += (cos(max(abs(offset.x) * 2.0, abs(offset.y))) - 1.0) * windStrength;
\t\t\t\tworldPos.y  += -length(totalPushXZ) * WIND_DIP + GetWindLift(heightWeight, windFade);
>>>

@swap-nolf shaders/shaders.properties
<<<
sliders=PT_VOXEL_RESOLUTION_X
>>>
<<<
sliders=WIND_YAW WIND_PITCH WIND_STRENGTH WIND_GUST WIND_GUST_FREQ PT_VOXEL_RESOLUTION_X
>>>

@swap shaders/lang/en_us.lang
<<<
option.LEAVES_AMPLITUDE=Leaves Waving Amplitude
>>>
<<<
option.LEAVES_AMPLITUDE=Leaves Waving Amplitude
option.WIND_YAW=Wind Yaw
option.WIND_YAW.comment=Horizontal wind direction in degrees (-360..360, Minecraft yaw: 0=+Z South, 90=-X West, 180=-Z North, -90=+X East). Keyframe smoothly without passing through zero.
option.WIND_PITCH=Wind Pitch
option.WIND_PITCH.comment=Vertical wind tilt in degrees (-90..90). Positive lifts foliage, negative presses down.
option.WIND_STRENGTH=Wind Strength
option.WIND_STRENGTH.comment=Global wind strength (-10..10). 0.0 = vanilla; negative reverses direction.
option.WIND_GUST=Wind Gust Amplitude
option.WIND_GUST.comment=Damped traveling gust wave amplitude (0..2). 0.0 = disabled (no effect).
option.WIND_GUST_FREQ=Wind Gust Frequency
option.WIND_GUST_FREQ.comment=Frequency of damped traveling gust waves (0.1..5.0). 1.0 = smooth natural meadow wave.
>>>

@swap shaders/lang/zh_cn.lang
<<<
option.LEAVES_AMPLITUDE=树叶摆动幅度
>>>
<<<
option.LEAVES_AMPLITUDE=树叶摆动幅度
option.WIND_YAW=风向角（水平）
option.WIND_YAW.comment=水平风向角度（-360~360°，与 MC 朝向一致：0=+Z南，90=-X西，180=-Z北，-90=+X东）。打关键帧转向时全程不断风。
option.WIND_PITCH=风倾角（垂直）
option.WIND_PITCH.comment=垂直风倾角（-90~90°）。正 = 托起，负 = 压向地面。
option.WIND_STRENGTH=全局风强度
option.WIND_STRENGTH.comment=全局风强度（-10~10）。0.0 = 完全原版，负值反向。
option.WIND_GUST=行进阵风幅度
option.WIND_GUST.comment=阻尼行进阵风波浪幅度（0~2）。0.0 = 关闭，无效果。
option.WIND_GUST_FREQ=行进阵风频率
option.WIND_GUST_FREQ.comment=阵风波浪频率（0.1~5.0）。1.0 = 舒缓自然的带阻尼震荡草浪。
>>>
"""


def main():
    os.makedirs(PATCH_DIR, exist_ok=True)
    for name, content in (("complementary.gw", COMP_GW), ("iterationrp.gw", IRP_GW)):
        path = os.path.join(PATCH_DIR, name)
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            f.write(content)
        print("written:", path, len(content), "chars")


if __name__ == "__main__":
    main()
