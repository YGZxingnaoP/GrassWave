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

**风吹草动！** · BBS + Iris shader curves for wind direction, plus two forms ("wind sphere" and "wind region") for local wind

![demo](docs/images/demo.webp)

*About 3 seconds of raw footage: a wind sphere pushes a ring outward from the impact point,
the grass bends and springs back; the global wind presses the whole field along its direction.*

---

## What it does

| | Feature | In one line |
|---|---|---|
| 🌬️ | **Global wind** | Three polar BBS shader-curve options `WIND_YAW / WIND_PITCH / WIND_STRENGTH`, keyframable without passing through zero. Direction, strength and the stretch of two-block plants are all controllable |
| 💥 | **Wind sphere form** | A sphere that only pushes grass near its surface. Use it for impacts, explosions, vortices |
| 🟩 | **Wind region form** | A box or ellipsoid that only pushes grass inside it. Each one can have its own direction and strength |
| 🔧 | **One-click patcher** | Two clicks in the BBS panel to patch your shaderpack (source pack is read-only, a failed patch deletes its own copy) |
| 🎞️ | **Native to BBS** | The wind is a shader curve and both winds are forms — everything is keyframable on the timeline and ships with your camera and actors |

---

## Three steps

### 1. Patch your shaderpack

BBS Settings → `风球（GrassWave）` → click your pack in the source list → click the matching patch → **一键补丁** (One-click patch).

![patcher](docs/images/01-patch.webp)

① Source list (every pack in `shaderpacks/`, listed verbatim — no name guessing)
② Patch list (the minimum supported shaderpack version is shown in parentheses)
③ One-click patch — on success it reports `完成：xxx_GrassWave（光影菜单里选它）`

### 2. Select the new pack

Pick the newly created `xxx_GrassWave` in the shader menu. **Your source pack is never modified**, so you can re-patch or switch packs at any time.

### 3. Make some wind

#### A. Global wind: keyframe the shader curves

![curves](docs/images/02-curves.webp)

① Four curve tracks appear on the timeline: `Wind Yaw` / `Wind Pitch` / `Wind Strength` / `太阳旋转`

- Select "曲线" (Curve) → "编辑关键帧" (Edit keyframes) to animate `WIND_YAW / WIND_PITCH / WIND_STRENGTH`

* **Polar coordinates (direction & strength decoupled)**: `WIND_YAW` (`-360° … 360°`, Minecraft convention: `0° = +Z South`, `90° = -X West`, `180° = -Z North`, `-90° = +X East`), `WIND_PITCH` (`-90° … 90°` updraft/downdraft), `WIND_STRENGTH` (`-10.0 … 10.0`, negative reverses direction)
* Keyframing `WIND_YAW` from `0°` to `180°` rotates smoothly along a constant-strength arc — **never dropping to zero in between**
* `WIND_STRENGTH = 0.0` = bit-for-bit identical to the untouched shaderpack

#### B. Morph: wind sphere and wind region awa

In BBS you add forms through the Morph / "Add Form" panel — both of them live there.

![Morph category](docs/images/06-morph.webp)

① The **风球** category that appears at the bottom of the panel (the `2` is the number of forms in it)
② Two icons: **blue ball = wind sphere, blue arrow = wind region**

Both are ordinary BBS forms: put them on any actor, stack several on one actor, keyframe each of them.

#### C. Wind sphere: only pushes near the sphere surface

![sphere](docs/images/03-sphere.webp)

① Select **风球** in the form list on the left (blue ball icon)
② The timeline lists its four parameters — `radius` / `strength` / `falloff` / `shell` — all keyframable

| Parameter | Default | Range | Meaning |
|---|---|---|---|
| `radius` | 3.0 | 0.25 – 64 | **Radius**: distance from the centre to the surface, in blocks. **The centre does not push grass**, only a layer near the surface does |
| `strength` | 1.0 | -8 – 8 | **Strength**: positive pushes outward, negative pulls inward (use negative for a vortex). Larger = the grass is bent further |
| `falloff` | 1.5 | 0.1 – 8 | **Falloff**: how fast the force drops to zero as you leave the surface. **Larger = a narrower affected range** (only right at the surface); around 1.0 the whole band pushes evenly |
| `shell` | 0.30 | 0.02 – 1 | **Shell thickness**: minimum width of the affected band, in multiples of the radius. 0.3 = at least 0.3×radius on both sides of the surface. A fast-moving sphere widens the band automatically (the recovery time is fixed at 0.35 s), so this is a lower bound |

Growing `radius` over time gives a shockwave expanding outward; keyframing the position sweeps a band of wind across the field.
Up to 8 spheres at once (adjustable in settings).

#### D. Wind region: blow inside one box / ellipsoid

![region](docs/images/04-region.webp)

① Select **风箱** in the same 风球 category (blue arrow icon)
② The timeline lists its ten parameters: `box` / `windYaw` / `windPitch` / `windStrength` / `localDir` / `fill` / `replace` / `shell` / `falloff` / `spread`

![region rotated](docs/images/05-region-rotated.webp)

① Two regions in the list, each with a different rotation — regions follow the Form's Transform (move, rotate, scale)

| Parameter | Default | Meaning |
|---|---|---|
| `box` | on | **Box shape**: on = cuboid, off = ellipsoid (the three axes of the ellipsoid may differ) |
| `windYaw` / `windPitch` / `windStrength` | 0 / 0 / 0 | **Polar wind**: `windYaw` (`-360° … 360°`), `windPitch` (`-90° … 90°`), `windStrength` (`-10 … 10`, `0` = off, negative reverses direction). Reversing direction sweeps smoothly without pausing at zero; quick preset buttons (`+X/-X/+Z/-Z/+Y/-Y/Zero`) are at the bottom of the panel |
| `localDir` | on | **Local direction**: on = wind direction is bound to the region's local axes and rotates automatically with Form Transform; off = fixed world direction |
| `fill` | on | **Inside**: on = the whole volume pushes; off = only a band at the boundary |
| `replace` | off | off: adds a push here, global wind unchanged. on: the push is identical, and additionally the **global wind direction** inside the box is swapped for the box's direction (magnitude unchanged — only the direction). With global wind at 0 there is no difference at all |
| `shell` | 0.30 | **Shell thickness**: lower bound of the boundary transition band, in multiples of the half length. 0.3 = 0.3×half-length inside and outside the boundary where the force fades in/out. With `fill` on it sets the **outer** fade width; with `fill` off it is a symmetric band on both sides of the boundary |
| `falloff` | 1.5 | **Falloff**: how fast it drops inside that transition band. **Larger = the force hugs the boundary** and vanishes sooner |
| `spread` | 0.0 | **Spread**: positive = extends the effect outside the region for a smoother transition. Negative = contracts inward, i.e. weakens progressively from the boundary inward (`-1` = weakest at the boundary, strongest at the centre) |
| Size | — | **Not a parameter** — use the transform's Transform → Scale. Base half length is 3 blocks: scale 1/1/1 = 6 blocks across; per-axis, so scale 5/2/5 = a flat 10×4×10 box |

Outside the region everything is bit-for-bit the untouched pack; regions and spheres coexist (max 4 regions).
Toggling `replace` **never changes how far the grass bends** — only the downwind direction inside the box.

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

> The implementation part.
> Read on if you're curious.

### 1. Three changes to the shader

| Change | What it does |
|---|---|
| Adds `WindControl.glsl` | Converts polar `WIND_YAW / WIND_PITCH / WIND_STRENGTH` into a 3D wind vector, horizontal unit direction `hdir`, strength, and horizontal fraction |
| Per-vertex region cache + displacement hook | Calls `GrassWavePrepareRegion()` once per vertex to cache all 4 regions, then combines `pack sway + downwind lean + sphere/region push` (all in **blocks**) for both grass and leaves |
| Upper half of two-block plants | Height weight becomes a linear `0 → 1 → 2` ramp matching Complementary's `waveMult` |

The two packs hook different places, with deliberately identical values:

| | Complementary | IterationRP |
|---|---|---|
| Hook | `DoWave()` prepares regions once; `DoWave_Foliage / DoWave_Leaves` apply global wind, sphere push and region combing | `WavingPlants()` calls `GrassWavePrepareRegion()` once in both grass and leaves branches, then adds sway / lean / sphere / region |
| Lean | `WIND_LEAN_FOLIAGE(5.0) × 0.1` = **0.5 blocks** | `WIND_LEAN_BLOCKS` = **0.5 blocks** (leaves ×0.8) |
| Vertical | `-(\|lean\| + \|horizontal push\|) × 0.10`, airflow `0.06/block` | same |
| Sample point | original world position **before** displacement; region Y uses `floor(y - 0.5)` | same (`gwSamplePos` / `gwLeafPos` captured first) |

`WIND_YAW / WIND_PITCH / WIND_STRENGTH` are keyframable because BBS rewrites `#define WIND_* 0.0 //[...]` into real uniforms (each option must also be registered in `lang/*.lang`).

### 2. Displacement formula

```glsl
raw  = vec3(-sin(yaw)*cos(pitch), sin(pitch), cos(yaw)*cos(pitch)) * strength
raw  = GrassWaveWind(raw)                         // replace regions: horizontal SLERP, no zero dead-zone
lean = hdir * 0.5 * |raw| * heightWeight          // downwind lean (blocks), whole field
sway = offset * windStrength                      // pack's own sway, untouched

push   = (f / |f|) * amp                          // sphere: vector add + soft knee, capped at 1.6 blocks
combed = D * along + P * (cross * 0.35)           // region: direction combing (keeps oscillation)
cover  = clamp(profSum, 0, 1) * min(hRg, 1)       // smooth zero crossing
wave.xz = mix(wave.xz, combed, cover) + fRg.xz * 0.5 + push.xz   // linear prof lean outside mix

worldPos    += wave * heightWeight
worldPos.y  += -(|lean| + |horizontal push|) * 0.10

heightWeight: single-block plants 0 → 1; upper half of two-block plants 1 → 2
```

When `WIND_STRENGTH = 0` and `waveCount = regionCount = 0`, the shader exits early and matches the untouched pack bit-for-bit.

### 3. The wind-sphere math

One sphere (`d = vertex − centre`, radius `R`, `x = |d|/R`, `dd = x − 1`):

```glsl
u    = |dd| / L
band = exp(-3u) * max(0, 1 - u*u)         // 1 at the surface; exactly 0 at |dd| >= L
infl = pow(band, falloff)                 // falloff = attenuation exponent, higher = tighter
f    = (d / |d|) * strength * infl        // forces of several spheres add up as vectors

L    = clamp(spd * 0.35 / R, shell, 1.0)              // affected band width (×R)
amp  = 1.6 * mag / (1.6 + mag),  mag = 0.5 * |f|       // soft knee → push (blocks)
```

| Quantity | Value | What it solves |
|---|---|---|
| `L = spd × 0.35 / R` | distance the wind front travels in 0.35 s | the front crosses `L×R` blocks in exactly 0.35 s → **recovery time is independent of radius and speed** |
| `max(0, 1-u²)` | zero at `u ≥ 1` | **exactly 0** at the centre and outside → grass always returns to its original shape |
| `1.6·mag/(1.6+mag)` | asymptote 1.6 blocks | **no hard plateau** → stronger settings keep changing the result |

`spd` = centre speed + radius change rate (frame delta + 0.15 s smoothing on the Java side), i.e. a continuous quantity. Every frame Java pushes the 8 nearest spheres as 65 uniforms (`wave{i}X/Y/Z/R/S/E/T/Spd` + `waveCount`, camera-relative), and the shader sums them.

### 4. The wind-region math

Each region pushes 17 uniforms (`rg{i}X/Y/Z/HX/HY/HZ/DX/DY/DZ/E/T/S/QX/QY/QZ/QW/M`) + `regionCount`, for 4 slots.

```glsl
// world → region local frame (skips quaternion cross-products when rot.w >= 0.99999)
l = (rot.w < 0.99999) ? conj(rot) · (p - c) : (p - c);     q = l / h
ddRaw  = box ? max(|qx|,|qy|,|qz|) - 1 : length(q) - 1
W      = T + max(k, 0)                                      // transition band width
maskIn = (fill && k < 0) ? ((ddRaw < 0) ? smoothstep(0, min(1, -k), -ddRaw) : 0) : 1
prof   = pow(exp(-3u) * max(0, 1-u*u), E) * maskIn          // prof = 1 inside; strictly 0 outside for negative spread
occ    = fill ? ((1 - smoothstep(0, W, ddRaw)) * maskIn) : prof
fadd  += dv * prof
```

Centre, scale and rotation come from inverting MC's camera view matrix: `E = V⁻¹ · M`, where `V` is the camera view matrix and `M` is the Form's render stack matrix. Basis extraction applies Gram-Schmidt orthonormalization and corrects negative-scale reflections (`det < 0`) so the quaternion is always a valid read-only `SO(3)` rotation. When off-screen for over 500 ms, `FilmWindCollector` falls back to `FilmMatrices` combined with `form.transform`, preserving full translation and rotation.

**Magnitude is aligned with the global wind**:

| | Global wind | Wind region | Wind sphere |
|---|---|---|---|
| Per unit of strength | `5.0 × 0.1` = **0.5 blocks** | `0.5 × \|dir\|` = **0.5 blocks** | soft knee, capped at 1.6 blocks |
| Direction | polar + downwind combing (sideways ×0.35) | polar/local + same combing (sideways ×0.35) | radially out of the centre |
| Replace transition | — | horizontal XZ SLERP (no zero dead-zone at 180°) | — |

- **Single evaluation per vertex**: `GrassWavePrepareRegion` runs the 4-region accumulator once per vertex and shares the cached result across wind replacement, lean, combing and lift (7×→1× in IterationRP, 3×→1× in Complementary).
- **Spheres and regions are computed separately and then added**, and region horizontal lean sits outside `mix` so transition falloff is strictly linear (`prof`) on both shaderpacks.
- **Plant base Y uses `floor(y - 0.5)`** so coincident seam vertices on two-block plants always share one base across both push and replace modes.
- **All sampling uses pre-displacement world coordinates** to prevent `displace → sample → displace more` tearing.

### 5. Key invariants

| Rule | Symptom if violated |
|---|---|
| Add only — never replace the whole sway with a constant | grass snaps back when wind fades (combing keeps the along-wind projection and weights `cover` by `min(hRg, 1)`) |
| Decouple direction & strength via **polar angles / SLERP** | Cartesian `(X,Y,Z)` or linear `mix` passes through zero when reversing 180°, pausing the wind mid-transition |
| Sample **before** displacing | `displace → sample → displace more` feedback tears tall grass in the middle |
| Base Y must be `floor(y - 0.5)`, not `floor(y)` | coincident seam vertices diverge by 1 block → plant splits |
| Wind direction must not enter noise sampling coordinates | IterationRP's `timer × direction` shifts the noise field wildly → field twitches |
| Add lean in **blocks**, never multiply by `windStrength` | lean pulses with gust noise and diverges from Complementary |
| Invert the view matrix and **never mutate cached quaternions** | in-place `conjugate()` inverts region rotation; uncorrected negative scale corrupts the quaternion |

---

## Building

You need **JDK 17** plus local BBS / Iris jars (not distributed with the repo): copy `local.properties.example` to
`local.properties` and fill in `bbs_jar=` / `iris_jar=` (or use the `BBS_JAR` / `IRIS_JAR` environment variables).

```bash
gradlew remapJar
```

The artifact lands in `build/libs/grasswave-1.1.1.jar`; drop it into `mods/`.

Environment: **Minecraft 1.20.1 · Fabric · BBS 2.7 · Iris 1.7.6**

### Checks (`tools/`)

```bash
python tools/verify_patch.py       # do the patch anchors still hit? (never modifies a source pack)
python tools/check_both_packs.py   # are the two .gw files, the Java code and the installed jar in sync?
python tools/check_shaders_static.py  # GLSL sanity after patching (definition order / braces / undefined calls)
python tools/annotate_shots.py     # regenerate the annotated tutorial images in docs/images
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
