<div align="center">
  <img src="docs/images/banner.webp" alt="WindStir / 风吹草动" width="100%">
</div>

# WindStir!

**English** ｜ [中文](README.md)

---

> ### A note from the author
>
> In a time long, long ago — the BlockBuster era — there seems to have been a buried technique:
> driving the wind through shader curves, expressed as directional swaying of grass blocks.
> Its use cases are actually very broad and it can produce all kinds of interesting effects.
> But so far in the BBS era there doesn't seem to be a good implementation or port —
> so maybe this BBS plugin can help a little.

---

## Showcase

**风吹草动！** · BBS + Iris shader curves for global wind & wheat waves, plus two forms ("wind sphere" and "wind region") for local wind

![demo](docs/images/demo.webp)

*About 3 seconds of raw footage: a wind sphere pushes a shockwave ring outward from the impact point, the grass bends and springs back; the global wind presses the whole field along its direction.*

![wheat wave showcase](docs/images/demo-gust.webp)

*About 2 seconds of raw footage: turning on the wind region's damped gust wave (`gust` / `gustFreq`) sends smooth, springy waves rolling across the wheat field.*

---

## What it does

| | Feature | In one line |
|---|---|---|
| 🌬️ | **Global wind & waves** | Five keyframable BBS shader curves for direction, tilt, strength, gust wave amplitude and frequency — spins 360° smoothly without pausing |
| 💥 | **Wind sphere form** | A hollow sphere that only pushes grass near its surface. Great for landing shockwaves, blasts, and inward vortices |
| 🟩 | **Wind region form** | A box or ellipsoid that only blows inside its volume. Move, rotate, scale it freely, stack multiple directions, and turn on local wheat waves |
| 🔧 | **One-click patcher** | Two clicks in the BBS panel to patch your shaderpack (source pack is never touched; auto-cleans on failure and warns when a patch update is available) |
| 🎞️ | **Native to BBS** | Global wind uses shader curves and local winds are ordinary BBS Forms — keyframe everything on the timeline alongside your camera and actors |

---

## Three steps

### 1. Patch your shaderpack

BBS Settings → `风球（GrassWave）` → click your pack in the source list → click the matching patch → **一键补丁** (One-click patch).

![patcher](docs/images/01-patch.webp)

① Source list (every pack in `shaderpacks/`, listed verbatim — renaming never breaks matching)
② Patch list (the minimum supported shaderpack version is shown in parentheses)
③ One-click patch — on success it reports `完成：xxx_GrassWave（光影菜单里选它）`

### 2. Select the new pack

Pick the newly created `xxx_GrassWave` in the shader menu. **Your source pack is never modified**, so you can re-patch or switch back at any time.

### 3. Make some wind

#### A. Global wind: keyframe the shader curves

Add the shader curves to your timeline to animate the world-wide wind just like any other track.

![curves](docs/images/02-curves.webp)

① Five global wind curves on the left: `Wind Gust Amplitude` / `Wind Gust Frequency` / `Wind Pitch` / `Wind Strength` / `Wind Yaw`
② Click **"编辑关键帧" (Edit keyframes)** on the right to start animating

| Curve | Default | Range | Plain-English guide |
|---|---|---|---|
| **Wind Strength** | `0.0` | `-10 … 10` | **How hard it blows**. `0` = completely untouched vanilla shader; higher pushes grass further; **negative reverses direction**. Try `0.5 – 1.5` for a breeze, `2.0 – 4.0` for a storm |
| **Wind Yaw** | `0°` | `-360° … 360°` | **Which compass direction it blows** (matches Minecraft F3 yaw: `0°` = +Z South, `90°` = -X West, `180°` = -Z North, `-90°` = +X East). Keyframing `0° → 180°` sweeps in a smooth arc — **the wind never drops to zero halfway** |
| **Wind Pitch** | `0°` | `-90° … 90°` | **Updraft or downdraft**. `0°` blows flat; positive lifts grass and leaves upward; negative presses them down |
| **Wind Gust Amplitude** | `0.0` | `0 … 2` | **How strong the rolling grass/wheat waves are**. `0` = steady wind; `0.6 – 1.2` creates organic waves that push foliage down and let it spring back naturally. *Requires a non-zero `Wind Strength` to be visible* |
| **Wind Gust Frequency** | `1.0` | `0.1 … 5` | **How fast and tightly spaced the waves travel**. `1.0` = relaxed natural meadow waves; lower (`0.5`) = slower & wider, higher (`2.0`) = brisk & choppy. *Works together with Gust Amplitude* |

> **Quick recipe**: Set `Wind Strength` to `1.5` and `Wind Gust Amplitude` to `1.0` for instant rolling wheat waves!

#### B. Morph: add Wind Sphere & Wind Region awa

Both forms live at the bottom of the Morph / "Add Form" panel.

![Morph category](docs/images/06-morph.webp)

① The **风球** category at the bottom (the `2` means two forms inside)
② Two icons: **blue ball = Wind Sphere, blue arrow = Wind Region**

They are regular BBS Forms: attach them to any actor, stack several on one actor, and move, rotate, scale or keyframe them normally.

#### C. Wind sphere: pushes only near its surface

Great for **landing shockwaves, explosions, sprint trails, or inward vortices**.

![sphere](docs/images/03-sphere.webp)

① Select **风球** (blue ball icon) in the left list
② All 4 parameters on the timeline (`radius` / `strength` / `falloff` / `shell`) can be keyframed

| Parameter | Default | Range | Plain-English guide |
|---|---|---|---|
| `radius` | `3.0` | `0.25 – 64` | **Sphere size (in blocks)**. The sphere is **hollow** — the centre doesn't push grass, only the shell near the surface does. Keyframing `0.5 → 12` makes an expanding shockwave ring |
| `strength` | `1.0` | `-8 – 8` | **Push power**. **Positive pushes outward** (blasts/shockwaves), **negative pulls inward** (vortices/suction). Higher bends grass further |
| `falloff` | `1.5` | `0.1 – 8` | **How sharp the ring feels**. Higher keeps the push tightly hugged to a thin band right on the surface; lower (`0.8 – 1.0`) feels fuller and softer |
| `shell` | `0.30` | `0.02 – 1` | **Minimum band thickness** (fraction of the radius: `0.3` = 30% of radius on both sides). Fast-moving spheres automatically widen the band so grass recovers smoothly; this sets the minimum floor |

*Tip*: Keyframing the sphere's position sweeps a moving gust across the field. Up to **8 spheres** at once (configurable in settings).

#### D. Wind region: blow inside one box or ellipsoid

Great for **wind tunnels, fans, canyon drafts, or local wheat waves** — everything outside the box stays completely untouched.

![region](docs/images/04-region.webp)

① Select **风箱** (blue arrow icon) in the left list
② All 14 parameters on the timeline can be keyframed; move, rotate and resize the box via the Form's **Transform → Move / Rotate / Scale**

| Parameter | Default | Range | Plain-English guide |
|---|---|---|---|
| `box` | `on` | on / off | **Shape**. On = rectangular box; off = ellipsoid (can be stretched independently on X/Y/Z) |
| `windStrength` | `0.0` | `-10 – 10` | **Wind power inside the box**. Starts at `0` (off) — raise it (e.g. `1.5`) to blow, or use negative to reverse. Regions are uncapped so extreme values can create dramatic stylized stretching |
| `windYaw` | `0°` | `-360° – 360°` | **Horizontal wind direction** (same convention as global `Wind Yaw`: `0°` = +Z South, `90°` = -X West, `180°` = -Z North, `-90°` = +X East); sweeps smoothly without stalling |
| `windPitch` | `0°` | `-90° – 90°` | **Up/down tilt**. Positive lifts foliage up; negative presses it down |
| `localDir` | `on` | on / off | **Follow box rotation**. On = rotating the Form rotates the wind with it (ideal for turning fans or sweeping gusts); off = wind stays locked to world coordinates |
| `fill` | `on` | on / off | **Solid or hollow**. On = blows everywhere inside the volume; off = blows only along the boundary wall |
| `replace` | `off` | on / off | **Override global wind**. Off = adds extra wind on top of global wind; on = smoothly replaces the global wind (direction, strength, and gust) inside the box with the box's own wind (sweeps through 180° smoothly without doubling); **set `windStrength = 0` to act as a calm wind shelter** |
| `shell` | `0.30` | `0.02 – 1` | **Edge softness** (fraction of half-size). Larger makes a smoother fade at the box boundary instead of a sudden cutoff |
| `falloff` | `1.5` | `0.1 – 8` | **Fade steepness**. Larger drops off sharply outside the edge; smaller tapers gently |
| `spread` | `0.0` | `-8 – 8` | **Expand outward or shrink inward**. Positive extends a soft outer tail past the box walls; negative fades inward from the walls (`-1` = zero at the walls, strongest at the centre) |
| `gust` | `0.0` | `0 – 2` | **Local wave amplitude**. `0` = steady; `0.6 – 1.2` sends springy rolling waves along the box's wind direction (see the wheat wave clip above). *Requires non-zero `windStrength`* |
| `gustFreq` | `1.0` | `0.1 – 5` | **Local wave speed & spacing**. `1.0` is smooth and natural; lower = slower, higher = faster |
| `exitFade` | `0.5` | `0 – 3` | **Recovery buffer after leaving the box (seconds)**. When the box moves away, shrinks, or is disabled, grass behind it settles smoothly over this duration instead of snapping upright (grass ahead is never disturbed early); set `0` to disable dynamic wake & fade-out |
| `exitRebound` | `0.0` | `0 – 1` | **Damped spring rebound on recovery**. `0` = off (smooth monotonic return); `0.3 – 0.6` adds a gentle inertial sway past upright before settling. *Wind region only; requires `exitFade > 0`* |
| **Size** | — | Transform Scale | **Controlled by Form Transform → Scale**, not a parameter. Scale `1/1/1` = `6×6×6` blocks; scale `5/1/5` = a `30×6×30` field box |

*Tip*: Regions and spheres mix freely (up to **4 regions** + **8 spheres** simultaneously).

---

## Supported shaderpacks

| Shaderpack | Patch | Minimum | Verified on |
|---|---|---|---|
| Complementary (Unbound / Reimagined) | `complementary.gw` | **r5.5+** | r5.9.3 / r5.8.1 |
| IterationRP (public build) | `iterationrp.gw` | **v0.8.26+** | v0.8.26 |

* **It matches the pack's internals, not its name**: the patcher does exact, character-for-character anchor matching inside fixed relative paths, so **renaming the pack (or the zip) can never break matching**.
* **It coexists with other patches**: it only replaces a **handful of fixed lines** and adds two self-contained files — it never rewrites a whole shader. A Complementary that is already IRLights-patched patches fine (all 10 anchors hit in testing), and IRLights' IterationRP patch only touches `lang/en_us.lang`, `shaders.properties` and the `_FS` programs, never the foliage files we edit — so the two stack (**IRLights first, then this patch**).
* Try it on newer versions too: if even one anchor misses, the patcher **deletes the copy** and tells you which line it was — it never leaves a pack that looks fine but is only half patched.
* Only two kinds of packs fail: ① ones that are already a `*_GrassWave` copy (pick the source pack instead); ② ones whose foliage code was already rewritten by a **similar** mod (e.g. the old `GrassWaving-test` variant) — those lines no longer exist. In that case it deletes the copy and names the missing line; for IterationRP use the **original public pack**.

---

## How it works

> Core formulas only — full technical notes live in [`docs/DEVNOTES.md`](docs/DEVNOTES.md) (Chinese).

### 1. Unified net wind field & displacement
```glsl
// Polar global wind (with global gust) -> true replace regions (horizontal atan SLERP; 0 = shelter) -> additive regions
rawGlobal = vec3(-sin(yaw)*cos(pitch), sin(pitch), cos(yaw)*cos(pitch)) * strength
netWind   = GrassWaveWind(rawGlobal * gustGlobal) + fRgAdd

// Comb pure vanilla sway ONCE along netWind (cross ×0.35); single dip from net horizontal push
combed      = D * dot(sway, D) + P * (dot(sway, P) * 0.35)
totalPushXZ = netWind.xz * 0.50 * heightWeight + pushSphere.xz
worldPos.xz += combed + totalPushXZ
worldPos.y  += -length(totalPushXZ) * 0.10 + netWind.y * 0.25 * heightWeight
// heightWeight: 0 → 1 single-block, 1 → 2 upper tall plant; root Y = floor(y - 0.5)
```

### 2. Damped wheat wave (`GrassWaveGust`)
4-harmonic steady-state response of a 2nd-order underdamped spring ($\omega_n = 2.4,\;\zeta = 0.22$; extrema `+1.00 → -0.47 → +0.23 → -0.11 → 0`), $C^\infty$ smooth with no hard clipping:
```glsl
wt   = 1.131 * freq,   k = 0.3491 * sqrt(freq)
warp = sin(0.35*k*c + 0.10*k*s - 0.12*wt*t) * 1.1       // slow lateral warp breaks parallel stripes
ph   = wt * t - k * s + warp

w    = 0.1434 + 0.3114*cos(ph - 1.3493) + 0.4250*cos(2*ph - 3.1380)
     + 0.1606*cos(3*ph + 0.5228)        + 0.0302*cos(4*ph - 0.9911)
gust = 1.0 + gustAmp * 0.90 * w
```

### 3. Wind sphere & wind region
```glsl
// Wind sphere (hollow shell + fixed 0.35s recovery + 1.6-block soft knee)
dd   = |p - c| / R - 1.0,   L = clamp(spd * 0.35 / R, shell, 1.0),   u = |dd| / L
f    = Σ (d / |d|) * strength * pow(exp(-3*u) * max(0, 1 - u*u), falloff)
amp  = 1.6 * mag / (1.6 + mag),   mag = 0.5 * |f|

// Wind region (view-matrix inversion E = V⁻¹·M; smooth S-curve edge + directional wake + optional rebound; uncapped linear add)
l      = (rot.w < 0.99999) ? conj(rot)·(p - c) : (p - c),   q = l / h
ddRaw  = box ? (max(|qx|, |qy|, |qz|) - 1) : (length(q) - 1)
W      = shell + max(spread / min(h), 0)
maskIn = (fill && k < 0) ? (ddRaw < 0 ? smoothstep(0, min(1, -k), -ddRaw) : 0) : 1
prof   = pow(1 - smoothstep(0, 1, clamp(|dd| / W, 0, 1)), falloff) * maskIn
// Directional wake (s ∈ [0, 1] traced behind motion, always 0 ahead; critically damped if rebound=0, underdamped if >0)
wake   = prof(q + s*w) * exp(-2.4*s) * (1 - s²)² * (rebound == 0 ? (1 + 2.4*s) : (cos(om*s) + 2.4/om*sin(om*s)))
fadd  += dv * gust * profPush
```

* **42 packed `vec4` uniforms**: 8 spheres (17) + 4 regions (25) uploaded per frame, with per-region `exitFade` fade-out on disable and a 0.25 s global fade-out when playback stops.
* **Per-vertex cache & early-out**: `GrassWavePrepareRegion / PrepareWind` runs once per foliage vertex (Complementary skips water/lava); zero wind exits immediately.
* **Seam & off-screen safety**: always samples pre-displacement coords; tall plants share root `floor(y - 0.5)`; off-screen > 0.5 s falls back to `FilmMatrices`.

---

## Building

You need **JDK 17** plus local BBS / Iris jars (not distributed with the repo): copy `local.properties.example` to
`local.properties` and fill in `bbs_jar=` / `iris_jar=` (or use the `BBS_JAR` / `IRIS_JAR` environment variables).

```bash
gradlew remapJar
```

The artifact lands in `build/libs/grasswave-1.1.4.jar`; drop it into `mods/`.

Environment: **Minecraft 1.20.1 · Fabric · BBS 2.7 · Iris 1.7.6**

### Checks (`tools/`)

```bash
python tools/verify_patch.py          # do the patch anchors still hit? (never modifies a source pack)
python tools/check_both_packs.py      # are the two .gw files, the Java code and the installed jar in sync?
python tools/check_shaders_static.py  # GLSL sanity after patching (definition order / braces / undefined calls)
python tools/annotate_shots.py        # regenerate the annotated tutorial images in docs/images
```

---

## Known limitations

1. Sphere / region data is **one frame late** (`RENDER_AFTER` runs after this frame's ground is drawn); imperceptible at 60 fps.
2. At most **8 spheres** and **4 regions**; those numbers are written once each in Java, the shader and both `.gw` files — change all together.
3. The patch hooks the shaderpack's **existing** foliage branches (vanilla materials / `mc_Entity`). Plants added by mods or resource packs that don't use those branches won't move.
4. IterationRP ships with plant waving disabled; the patch **forces `WAVING_PLANTS` on** (otherwise the injected code isn't even compiled). `SHADOW_WAVING_PLANTS` stays off by default.
5. The patcher **does not reload the shader** for you — select the new pack in the shader menu afterwards.
6. The guides (3 rings + 3 axes for a sphere, 12 edges + 3 axes + an arrow for a region) follow GrassWave's `show_guides`; they can optionally follow **BBS Cubed**'s "IRL" visibility toggle (`follow_irl_visibility`, on by default). Turn it off and only GrassWave's own switch matters; with Cubed absent the option has no effect.
7. Positions and rotations come from inverting the real camera view matrix; if a Form has been off-screen for more than 0.5 s, `FilmWindCollector` falls back to `FilmMatrices` + `form.transform` so translation, rotation and scale are preserved.
8. The wind sphere is isotropic: with a non-uniform Form scale its radius uses the average of the three axes.

---

## License

[MIT](LICENSE) © 2025 GrassWave

Development notes, dead ends and deeper technical details live in [`docs/DEVNOTES.md`](docs/DEVNOTES.md) (Chinese).
