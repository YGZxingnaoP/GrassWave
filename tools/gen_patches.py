# -*- coding: utf-8 -*-
"""从共享 GLSL 模板同步生成 complementary.gw 与 iterationrp.gw（强制 LF 换行）。

用法：
    python tools/gen_patches.py
"""
import os

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
PATCH_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "grasswave", "patches")

VERSION = 41

YAW_VALS = " ".join(f"{v:.1f}" for v in range(-360, 362, 2))
PITCH_VALS = " ".join(f"{v:.1f}" for v in range(-90, 91, 1))
STR_VALS = " ".join(f"{v / 10:.1f}" for v in range(-100, 101))

WIND_DEFINES = (
    "    // GrassWave：全局风向（极坐标，BBS 光影曲线可调）。WIND_STRENGTH = 0.0 时完全等于原包。\n"
    f"    #define WIND_YAW 0.0 //[{YAW_VALS}]\n"
    f"    #define WIND_PITCH 0.0 //[{PITCH_VALS}]\n"
    f"    #define WIND_STRENGTH 0.0 //[{STR_VALS}]"
)

UNIFORMS = """uniform float waveCount;
uniform float wave1X; uniform float wave1Y; uniform float wave1Z; uniform float wave1R; uniform float wave1S; uniform float wave1E; uniform float wave1T; uniform float wave1Spd;
uniform float wave2X; uniform float wave2Y; uniform float wave2Z; uniform float wave2R; uniform float wave2S; uniform float wave2E; uniform float wave2T; uniform float wave2Spd;
uniform float wave3X; uniform float wave3Y; uniform float wave3Z; uniform float wave3R; uniform float wave3S; uniform float wave3E; uniform float wave3T; uniform float wave3Spd;
uniform float wave4X; uniform float wave4Y; uniform float wave4Z; uniform float wave4R; uniform float wave4S; uniform float wave4E; uniform float wave4T; uniform float wave4Spd;
uniform float wave5X; uniform float wave5Y; uniform float wave5Z; uniform float wave5R; uniform float wave5S; uniform float wave5E; uniform float wave5T; uniform float wave5Spd;
uniform float wave6X; uniform float wave6Y; uniform float wave6Z; uniform float wave6R; uniform float wave6S; uniform float wave6E; uniform float wave6T; uniform float wave6Spd;
uniform float wave7X; uniform float wave7Y; uniform float wave7Z; uniform float wave7R; uniform float wave7S; uniform float wave7E; uniform float wave7T; uniform float wave7Spd;
uniform float wave8X; uniform float wave8Y; uniform float wave8Z; uniform float wave8R; uniform float wave8S; uniform float wave8E; uniform float wave8T; uniform float wave8Spd;

uniform float regionCount;
uniform float rg1X; uniform float rg1Y; uniform float rg1Z; uniform float rg1HX; uniform float rg1HY; uniform float rg1HZ; uniform float rg1DX; uniform float rg1DY; uniform float rg1DZ; uniform float rg1E; uniform float rg1T; uniform float rg1S; uniform float rg1QX; uniform float rg1QY; uniform float rg1QZ; uniform float rg1QW; uniform float rg1M;
uniform float rg2X; uniform float rg2Y; uniform float rg2Z; uniform float rg2HX; uniform float rg2HY; uniform float rg2HZ; uniform float rg2DX; uniform float rg2DY; uniform float rg2DZ; uniform float rg2E; uniform float rg2T; uniform float rg2S; uniform float rg2QX; uniform float rg2QY; uniform float rg2QZ; uniform float rg2QW; uniform float rg2M;
uniform float rg3X; uniform float rg3Y; uniform float rg3Z; uniform float rg3HX; uniform float rg3HY; uniform float rg3HZ; uniform float rg3DX; uniform float rg3DY; uniform float rg3DZ; uniform float rg3E; uniform float rg3T; uniform float rg3S; uniform float rg3QX; uniform float rg3QY; uniform float rg3QZ; uniform float rg3QW; uniform float rg3M;
uniform float rg4X; uniform float rg4Y; uniform float rg4Z; uniform float rg4HX; uniform float rg4HY; uniform float rg4HZ; uniform float rg4DX; uniform float rg4DY; uniform float rg4DZ; uniform float rg4E; uniform float rg4T; uniform float rg4S; uniform float rg4QX; uniform float rg4QY; uniform float rg4QZ; uniform float rg4QW; uniform float rg4M;"""

SHARED_WAVE_CORE = """vec3 GrassWaveOne(vec3 p, vec3 c, float r, float s, float e, float t, float spd) {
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

    f += GrassWaveOne(p, vec3(wave1X, wave1Y, wave1Z), wave1R, wave1S, wave1E, wave1T, wave1Spd);
    if (waveCount > 1.5) f += GrassWaveOne(p, vec3(wave2X, wave2Y, wave2Z), wave2R, wave2S, wave2E, wave2T, wave2Spd);
    if (waveCount > 2.5) f += GrassWaveOne(p, vec3(wave3X, wave3Y, wave3Z), wave3R, wave3S, wave3E, wave3T, wave3Spd);
    if (waveCount > 3.5) f += GrassWaveOne(p, vec3(wave4X, wave4Y, wave4Z), wave4R, wave4S, wave4E, wave4T, wave4Spd);
    if (waveCount > 4.5) f += GrassWaveOne(p, vec3(wave5X, wave5Y, wave5Z), wave5R, wave5S, wave5E, wave5T, wave5Spd);
    if (waveCount > 5.5) f += GrassWaveOne(p, vec3(wave6X, wave6Y, wave6Z), wave6R, wave6S, wave6E, wave6T, wave6Spd);
    if (waveCount > 6.5) f += GrassWaveOne(p, vec3(wave7X, wave7Y, wave7Z), wave7R, wave7S, wave7E, wave7T, wave7Spd);
    if (waveCount > 7.5) f += GrassWaveOne(p, vec3(wave8X, wave8Y, wave8Z), wave8R, wave8S, wave8E, wave8T, wave8Spd);

    return f;
}

vec3 GrassWaveRegionSamplePos(vec3 worldPos, float baseY) {
    vec3 p = worldPos - cameraPosition;

    p.y = baseY + 0.5 - cameraPosition.y;

    return p;
}

void GrassWaveRegionAdd(vec3 p, vec3 c, vec3 h, vec3 dv, vec4 rot,
                        float e, float t, float s, float m,
                        inout vec3 fadd, inout vec3 vrep, inout float occAdd, inout float occRep,
                        inout float profSum) {
    if (h.x <= 0.001) return;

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
    float ddRaw = (box > 0.5)
        ? (max(max(abs(q.x), abs(q.y)), abs(q.z)) - 1.0)
        : (length(q) - 1.0);

    float T       = max(t, 1e-3);
    float halfRef = min(h.x, min(h.y, h.z));
    float k       = s / max(halfRef, 1e-3);
    float W       = T + max(k, 0.0);

    float dd   = (fill > 0.5) ? max(ddRaw, 0.0) : ddRaw;
    float u    = abs(dd) / W;
    float band = exp(-3.0 * u) * max(0.0, 1.0 - u * u);

    float maskIn = 1.0;
    if (fill > 0.5 && k < 0.0) {
        maskIn = (ddRaw < 0.0) ? smoothstep(0.0, min(1.0, -k), clamp(-ddRaw, 0.0, 1.0)) : 0.0;
    }
    float prof = pow(band, max(e, 0.5)) * maskIn;

    float occ = (fill > 0.5) ? ((1.0 - smoothstep(0.0, W, ddRaw)) * maskIn) : prof;

    fadd += dv * prof;
    profSum += prof;

    if (replace > 0.5) {
        occRep += occ;
        vrep += dv * GW_REGION_WIND_SCALE * occ;
    } else {
        occAdd += occ;
    }
}

void GrassWaveRegionAccum(vec3 p, out vec3 fadd, out vec3 vrep, out float takeOver, out float profSum) {
    fadd = vec3(0.0);
    vrep = vec3(0.0);
    takeOver = 0.0;
    profSum = 0.0;

    if (regionCount < 0.5) return;

    float occAdd = 0.0;
    float occRep = 0.0;

    if (rg1HX > 0.001) GrassWaveRegionAdd(p, vec3(rg1X, rg1Y, rg1Z), vec3(rg1HX, rg1HY, rg1HZ), vec3(rg1DX, rg1DY, rg1DZ), vec4(rg1QX, rg1QY, rg1QZ, rg1QW), rg1E, rg1T, rg1S, rg1M, fadd, vrep, occAdd, occRep, profSum);
    if (GW_REGION_COUNT > 1 && rg2HX > 0.001) GrassWaveRegionAdd(p, vec3(rg2X, rg2Y, rg2Z), vec3(rg2HX, rg2HY, rg2HZ), vec3(rg2DX, rg2DY, rg2DZ), vec4(rg2QX, rg2QY, rg2QZ, rg2QW), rg2E, rg2T, rg2S, rg2M, fadd, vrep, occAdd, occRep, profSum);
    if (GW_REGION_COUNT > 2 && rg3HX > 0.001) GrassWaveRegionAdd(p, vec3(rg3X, rg3Y, rg3Z), vec3(rg3HX, rg3HY, rg3HZ), vec3(rg3DX, rg3DY, rg3DZ), vec4(rg3QX, rg3QY, rg3QZ, rg3QW), rg3E, rg3T, rg3S, rg3M, fadd, vrep, occAdd, occRep, profSum);
    if (GW_REGION_COUNT > 3 && rg4HX > 0.001) GrassWaveRegionAdd(p, vec3(rg4X, rg4Y, rg4Z), vec3(rg4HX, rg4HY, rg4HZ), vec3(rg4DX, rg4DY, rg4DZ), vec4(rg4QX, rg4QY, rg4QZ, rg4QW), rg4E, rg4T, rg4S, rg4M, fadd, vrep, occAdd, occRep, profSum);

    takeOver = clamp(occRep, 0.0, 1.0) * (1.0 - clamp(occAdd, 0.0, 1.0));
}

vec3  gwRgFadd     = vec3(0.0);
vec3  gwRgVrep     = vec3(0.0);
float gwRgTakeOver = 0.0;
float gwRgProfSum  = 0.0;

void GrassWavePrepareRegion(vec3 worldPos, float baseY) {
    if (regionCount < 0.5) {
        gwRgFadd = vec3(0.0);
        gwRgVrep = vec3(0.0);
        gwRgTakeOver = 0.0;
        gwRgProfSum = 0.0;
        return;
    }

    GrassWaveRegionAccum(GrassWaveRegionSamplePos(worldPos, baseY), gwRgFadd, gwRgVrep, gwRgTakeOver, gwRgProfSum);
}

/* 替换模式：水平 XZ 平面角度球面插值（SLERP），180° 反向绕弧过渡不经过零点死区 */
vec3 GrassWaveWind(vec3 raw) {
    float len = length(raw);

    if (len < 1e-5 || gwRgTakeOver <= 1e-5) return raw;

    float vlen = length(gwRgVrep);

    if (vlen < 1e-5) return raw;

    float t = gwRgTakeOver * min(vlen, 1.0);
    vec3 target = (gwRgVrep / vlen) * len;

    vec2 hRaw = raw.xz;
    vec2 hTgt = target.xz;
    float rLen = length(hRaw);
    float tLen = length(hTgt);

    if (rLen > 1e-4 && tLen > 1e-4) {
        vec2 a = hRaw / rLen;
        vec2 b = hTgt / tLen;
        float d = clamp(dot(a, b), -1.0, 1.0);
        float crossZ = a.x * b.y - a.y * b.x;
        float ang = acos(d);
        float dirSign = (abs(crossZ) < 1e-4) ? 1.0 : sign(crossZ);
        float rotAng = dirSign * ang * t;
        float cs = cos(rotAng);
        float sn = sin(rotAng);
        vec2 hDir = vec2(a.x * cs - a.y * sn, a.x * sn + a.y * cs);
        float hMag = mix(rLen, tLen, t);

        return vec3(hDir.x * hMag, mix(raw.y, target.y, t), hDir.y * hMag);
    }

    return mix(raw, target, t);
}"""

COMP_GW = f"""@target Complementary
@name Complementary
@minpack r5.5+
@tested r5.9.3 / r5.8.1
@version {VERSION}

@file shaders/lib/misc/windControl.glsl
<<<
/* WindControl — 极坐标可编辑全局风向（Complementary 公共包版 v{VERSION}） */

#ifndef INCLUDE_WIND_CONTROL
#define INCLUDE_WIND_CONTROL

#define WIND_CROSS_SCALE 0.35
#define WIND_DIP 0.10
#define WIND_LEAN_FOLIAGE 5.0
#define WIND_LEAN_LEAVES 4.0
#define WIND_LIFT_SCALE 0.6
#define WIND_LIFT_MAX 8.0

vec3 GrassWaveWind(vec3 raw);

vec3 GetWindRaw() {{
    if (abs(WIND_STRENGTH) < 1e-5) return vec3(0.0);

    float yr = radians(WIND_YAW);
    float pr = radians(WIND_PITCH);
    float cp = cos(pr);

    return vec3(-sin(yr) * cp, sin(pr), cos(yr) * cp) * WIND_STRENGTH;
}}

vec3 GetWindRawAt() {{
    return GrassWaveWind(GetWindRaw());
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

vec4 GetWindVector() {{
    return WindVectorOf(GetWindRaw());
}}

vec4 GetWindVectorAt() {{
    return WindVectorOf(GetWindRawAt());
}}

vec3 ApplyWindToWave(vec3 wave, float leanAmount) {{
    vec3 raw = GetWindRawAt();
    vec4 w = WindVectorOf(raw);

    if (w.z <= 0.0) return wave;

    float len = w.z;
    float hFrac = w.w;
    float blend = min(len, 1.0);

    if (hFrac > 1e-4) {{
        vec2 D = w.xy;
        vec2 P = vec2(-D.y, D.x);

        float along = dot(wave.xz, D);
        float cross = dot(wave.xz, P);

        vec2 dir = D * (along + leanAmount * len) + P * (cross * WIND_CROSS_SCALE);

        wave.xz = mix(wave.xz, dir, blend * hFrac);
    }}

    float dip = -length(wave.xz) * WIND_DIP * blend;
    float lift = clamp(raw.y * WIND_LIFT_SCALE, -WIND_LIFT_MAX, WIND_LIFT_MAX);

    wave.y += dip + lift;

    return wave;
}}

#endif
>>>

@file shaders/lib/misc/grasswave.glsl
<<<
#ifndef INCLUDE_GRASSWAVE_C
#define INCLUDE_GRASSWAVE_C

{UNIFORMS}

#define GW_SHELL    0.30
#define GW_TAU      0.35
#define GW_TAIL_MAX 1.00
#define GW_DIP      0.10
#define GW_PUSH_CAP 1.60
#define GW_REGION_LEAN 0.50
#define GW_REGION_WIND_SCALE 0.76
#define GW_REGION_COUNT 4

{SHARED_WAVE_CORE}

vec3 GrassWaveApply(vec3 wave, vec3 worldPos, float lean) {{
    if (waveCount < 0.5 && regionCount < 0.5) return wave;

    vec3 p = worldPos - cameraPosition;
    vec3 fSp = GrassWaveForce(p);

    vec3 pushSp = vec3(0.0);
    float hlSp = length(fSp.xz);

    if (hlSp > 1e-5) {{
        float mag = lean * hlSp;
        float amp = GW_PUSH_CAP * mag / (GW_PUSH_CAP + max(mag, 0.0));

        pushSp = (fSp / hlSp) * amp;
    }}

    float hRg = length(gwRgFadd.xz);
    float cover = clamp(gwRgProfSum, 0.0, 1.0) * min(hRg, 1.0);

    if (cover > 0.0 && hRg > 1e-5) {{
        vec2 D = gwRgFadd.xz / hRg;
        vec2 P = vec2(-D.y, D.x);

        float along = dot(wave.xz, D);
        float cross = dot(wave.xz, P);
        vec2 combed = D * along + P * (cross * WIND_CROSS_SCALE);

        wave.xz = mix(wave.xz, combed, cover);
    }}

    wave.xz += gwRgFadd.xz * GW_REGION_LEAN + pushSp.xz;
    wave.y  += gwRgFadd.y * GW_REGION_LEAN;
    wave.y  -= (GW_REGION_LEAN * hRg + length(pushSp.xz)) * GW_DIP;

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
void DoWave(inout vec3 playerPos, int mat) {{
    vec3 worldPos = playerPos.xyz + cameraPosition.xyz;
>>>
<<<
void DoWave(inout vec3 playerPos, int mat) {{
    vec3 worldPos = playerPos.xyz + cameraPosition.xyz;

    GrassWavePrepareRegion(worldPos, floor(worldPos.y - 0.5));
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

    wave = ApplyWindToWave(wave, WIND_LEAN_FOLIAGE);
>>>

@swap shaders/lib/materials/materialMethods/wavingBlocks.glsl
<<<
    wave *= 1.0 - inSnowy; // Leaves with snow on top look wrong
>>>
<<<
    wave *= 1.0 - inSnowy; // Leaves with snow on top look wrong

    wave = ApplyWindToWave(wave, WIND_LEAN_LEAVES);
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
    wave = GrassWaveApply(wave, playerPos.xyz + cameraPosition.xyz, 0.5);

    playerPos.xyz += wave * waveMult;
>>>

@swap-nolf shaders/shaders.properties
<<<
    sliders=
>>>
<<<
    sliders=WIND_YAW WIND_PITCH WIND_STRENGTH 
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
option.WAVING_I_RAIN_MULT=§eWaving Rain Multiplier§r
>>>
"""

IRP_GW = f"""@target IterationRP
@name IterationRP
@minpack v0.8.26+
@version {VERSION}

@file shaders/Lib/IndividualFunctions/WindControl.glsl
<<<
/* WindControl — 极坐标可编辑全局风向（IterationRP 版 v{VERSION}） */

#ifndef INCLUDE_WIND_CONTROL
#define INCLUDE_WIND_CONTROL

#define WIND_CROSS_SCALE 0.35
#define WIND_LEAN_BLOCKS 0.50
#define WIND_LEAF_SCALE 0.80
#define WIND_DIP 0.10
#define WIND_LIFT_SCALE 0.06
#define WIND_LIFT_MAX 0.8

vec3 GrassWaveWind(vec3 raw);

vec3 GetWindRaw() {{
    if (abs(WIND_STRENGTH) < 1e-5) return vec3(0.0);

    float yr = radians(WIND_YAW);
    float pr = radians(WIND_PITCH);
    float cp = cos(pr);

    return vec3(-sin(yr) * cp, sin(pr), cos(yr) * cp) * WIND_STRENGTH;
}}

vec3 GetWindRawAt() {{
    return GrassWaveWind(GetWindRaw());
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

vec4 GetWindVector() {{
    return WindVectorOf(GetWindRawAt());
}}

vec2 FoldOffsetToWind(vec2 offset) {{
    vec4 w = GetWindVector();

    if (w.z <= 0.0 || w.w <= 1e-4) return offset;

    float blend = min(w.z, 1.0) * w.w;

    vec2 D = w.xy;
    vec2 P = vec2(-D.y, D.x);

    float along = dot(offset, D);
    float cross = dot(offset, P);

    vec2 folded = D * along + P * (cross * WIND_CROSS_SCALE);

    return mix(offset, folded, blend);
}}

vec2 GetWindLean(vec2 fallback, float heightWeight, float fade) {{
    vec4 w = GetWindVector();

    if (w.z <= 0.0 || w.w <= 1e-4) return fallback;

    float blend = min(w.z, 1.0) * w.w;
    vec2 lean = w.xy * (WIND_LEAN_BLOCKS * w.z * heightWeight * fade);

    return mix(fallback, lean, blend);
}}

vec3 GetWindSwayDir(vec3 fallbackDir) {{
    vec3 raw = GetWindRawAt();
    vec4 w = WindVectorOf(raw);

    if (w.z <= 0.0) return fallbackDir;

    float blend = min(w.z, 1.0);
    float horizScale = length(fallbackDir.xz);
    vec2 hDir = (w.w > 1e-4) ? (w.xy * horizScale) : fallbackDir.xz;
    float vDir = fallbackDir.y + clamp(raw.y * 0.25, -1.0, 1.0);
    vec3 dir = vec3(hDir.x, vDir, hDir.y);

    return mix(fallbackDir, dir, blend);
}}

float GetWindLift() {{
    vec3 raw = GetWindRawAt();

    if (length(raw) < 1e-5) return 0.0;

    return clamp(raw.y * WIND_LIFT_SCALE, -WIND_LIFT_MAX, WIND_LIFT_MAX);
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
#define GW_REGION_WIND_SCALE 0.76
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

vec2 GrassWaveRegionLean(float heightWeight) {{
    return gwRgFadd.xz * (WIND_LEAN_BLOCKS * heightWeight);
}}

float GrassWaveRegionLift(float heightWeight) {{
    return gwRgFadd.y * (WIND_LEAN_BLOCKS * heightWeight);
}}

vec2 GrassWaveComb(vec2 off) {{
    float h = length(gwRgFadd.xz);
    float cover = clamp(gwRgProfSum, 0.0, 1.0) * min(h, 1.0);

    if (cover <= 0.0 || h < 1e-5) return off;

    vec2 D = gwRgFadd.xz / h;
    vec2 P = vec2(-D.y, D.x);
    vec2 combed = D * dot(off, D) + P * (dot(off, P) * WIND_CROSS_SCALE);

    return mix(off, combed, cover);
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
#include "/Lib/IndividualFunctions/WindControl.glsl"
#include "/Lib/Misc/grasswave_irp.glsl"

void WavingPlants(inout vec4 worldPos, float lightmap){{
>>>

@swap shaders/Lib/IndividualFunctions/WavingPlants.glsl
<<<
\t\t\t\tworldPos.xyz += sin(timer * (120.0 / vec3(19.0, 11.0, 17.0)) + worldPos.x * 1.2 - worldPos.z * 1.5) * vec3(1.0, 0.5, 1.0) * windStrength * rainAmp.x;
>>>
<<<
\t\t\t\tvec3 gwLeafPos = worldPos.xyz;
\t\t\t\tGrassWavePrepareRegion(gwLeafPos, floor(gwLeafPos.y - 0.5));
\t\t\t\tworldPos.xyz += sin(timer * (120.0 / vec3(19.0, 11.0, 17.0)) + worldPos.x * 1.2 - worldPos.z * 1.5) * GetWindSwayDir(vec3(1.0, 0.5, 1.0)) * windStrength * rainAmp.x;
\t\t\t\tfloat gwLeafWeight = WIND_LEAF_SCALE * windFade;
\t\t\t\tvec2 gwLeafLean = GetWindLean(vec2(0.0), WIND_LEAF_SCALE, windFade);
\t\t\t\tvec2 gwLeafRg = GrassWaveRegionLean(gwLeafWeight);
\t\t\t\tvec2 gwLeafPush = GrassWavePush(gwLeafPos, gwLeafWeight);
\t\t\t\tworldPos.xz += gwLeafLean + gwLeafPush + gwLeafRg;
\t\t\t\tworldPos.y  += -(length(gwLeafLean) + length(gwLeafRg) + length(gwLeafPush)) * WIND_DIP + (GetWindLift() + GrassWaveRegionLift(1.0)) * gwLeafWeight;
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

\t\t\t\tworldPos.xz += GrassWaveComb(FoldOffsetToWind(offset)) * windStrength;

\t\t\t\tvec2 windLean = GetWindLean(vec2(-0.05, 0.02) * rainAmp.x * windStrength, heightWeight, windFade);
\t\t\t\tworldPos.xz += windLean;

\t\t\t\tvec2 regionLean = GrassWaveRegionLean(heightWeight * windFade);
\t\t\t\tvec2 spherePush = GrassWavePush(gwSamplePos, heightWeight * windFade);
\t\t\t\tworldPos.xz += spherePush + regionLean;

\t\t\t\tworldPos.y  += (cos(max(abs(offset.x) * 2.0, abs(offset.y))) - 1.0) * windStrength;
\t\t\t\tworldPos.y  += -(length(windLean) + length(regionLean) + length(spherePush)) * WIND_DIP;
\t\t\t\tworldPos.y  += GetWindLift() * heightWeight * windFade;
\t\t\t\tworldPos.y  += GrassWaveRegionLift(heightWeight * windFade);
>>>

@swap-nolf shaders/shaders.properties
<<<
sliders=PT_VOXEL_RESOLUTION_X
>>>
<<<
sliders=WIND_YAW WIND_PITCH WIND_STRENGTH PT_VOXEL_RESOLUTION_X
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
