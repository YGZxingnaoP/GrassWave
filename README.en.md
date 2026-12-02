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

**风吹草动！** · A BBS shader addon that makes wind actually blow across the grass
*Shader-curve driven wind direction + a "wind sphere" impact wave*

![demo](docs/images/demo.webp)

*About 3 seconds of raw footage: a wind sphere blasts an expanding ring outward from the impact point,
the grass bends and springs back frame by frame; the global wind pushes the whole field along its direction.*

---

## What it does

| | Feature | In one line |
|---|---|---|
| 🌬️ | **Global wind** | Three BBS shader-curve options `WIND_DIR_X / Y / Z`, keyframable. Direction, strength, and the stretch of the upper half of two-block plants are all controllable |
| 💥 | **Wind sphere form** | A hollow spherical shell you can place and keyframe; only the thin layer near the surface pushes the grass → impact waves, explosions, vortices |
| 🔧 | **One-click patcher** | Pick your pack and a patch from two lists; the source pack is read-only, and a failed patch deletes its own copy (never leaves a half-patched pack) |
| 🎞️ | **Native to BBS** | The wind is a **shader curve**, the sphere is a **Form** — both keyframable on the BBS timeline, so they ship together with your camera and actors |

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

① Four curve tracks appear on the timeline: `Wind Direction X…` / `Wind Vertical (U…` / `Wind Direction Z…` / `太阳旋转`
② Select "曲线" (Curve) → "编辑关键帧" (Edit keyframes) to animate `WIND_DIR_*`

* The three values form a **vector**: direction = where the wind blows to, length = strength (values above 1 keep increasing the lean/stretch)
* All three at `0` = bit-for-bit identical to the untouched shaderpack
* Range `-10.0 … 10.0`, step `0.1`; `WIND_DIR_Y` is the updraft / downdraft

#### B. Wind sphere: a heavy-object impact wave

![form](docs/images/03-form.webp)

① A new **风球 (Wind Sphere)** category at the bottom of the forms panel — drop one into your film and you're done

![parameters](docs/images/04-params.webp)

① The four parameters: `radius` / `strength` / `falloff` / `shell`

| Parameter | Meaning |
|---|---|
| `radius` | Sphere radius in blocks. The sphere is **hollow** — nothing near the centre is pushed |
| `strength` | Strength; **negative = pull inward** (vortices / implosions) |
| `falloff` | Shell sharpness: higher = only a very thin shell reacts (`0.1` ≈ nearly a solid ball) |
| `shell` | Shell thickness relative to radius: `0.3` = only ±0.3R is affected, everything else stays untouched |
| Limit | 8 spheres at once (`风球数量上限` in settings, 0–8); overlapping forces add up as vectors |

To make it move, keyframe the sphere itself (position / radius) — growing the radius over time gives an expanding shockwave.

---

## Supported shaderpacks

| Shaderpack | Patch | Minimum | Verified on |
|---|---|---|---|
| Complementary (Unbound / Reimagined) | `complementary.gw` | **r5.5+** | Unbound r5.9.3 / Reimagined r5.8.1 |
| IterationRP (public build) | `iterationrp.gw` | **v0.8.26+** | v0.8.26 |

* **It matches the pack's internals, not its name**: the patcher does exact, character-for-character anchor matching inside fixed relative paths, so **renaming the pack (or the zip) can never break matching**.
* **It coexists with other patches**: it only replaces a **handful of fixed lines** and adds two self-contained files — it never rewrites a whole shader. A Complementary that is already IRLights-patched patches fine (all 10 anchors hit in testing), and IRLights' IterationRP patch only touches `lang/en_us.lang`, `shaders.properties` and the `_FS` programs, never the foliage files we edit — so the two stack (**IRLights first, then this patch**).
* Try it on newer versions too: if even one anchor misses, the patcher **deletes the copy** and tells you which line it was — it never leaves a pack that looks fine but is only half patched.
* Only two kinds of packs fail: ① ones that are already a `*_GrassWave` copy (pick the source pack instead); ② ones whose foliage code was already rewritten by a **similar** mod (e.g. the old `GrassWaving-test` variant) — those lines no longer exist. In that case it deletes the copy and names the missing line; for IterationRP use the **original public pack**.

---

## How it works (by deepdeek-v4.1flash-1017)

### 1. Three changes to the shader

| Change | What it does |
|---|---|
| Adds `WindControl.glsl` | Turns `WIND_DIR_X/Y/Z` into "horizontal unit direction `hdir` + strength `\|W\|` + horizontal fraction" for the foliage code |
| Replaces one displacement line | Grass displacement becomes `original sway + downwind lean + sphere push` (all three in **blocks**) |
| Upper half of 2-block plants | Height weight goes from "rigid translation" to a straight `0 → 1 → 2`, matching Complementary's `waveMult` |

The injection point differs per pack, the resulting numbers are deliberately identical:

| | Complementary | IterationRP |
|---|---|---|
| Injected at | the `wave` vector in `DoWave_Foliage()` (`wave.xz += push`) | `worldPos` in `WavingPlants()` |
| Lean | `WIND_LEAN_FOLIAGE(5.0) × 0.1` = **0.5 blocks** | `WIND_LEAN_BLOCKS` = **0.5 blocks** |
| Vertical | `-\|lean\| × 0.10`, updraft `0.06/block` | same |

`WIND_DIR_*` is keyframable because BBS rewrites `#define WIND_DIR_X 0.0 //[...]` into a real uniform (the name must also be registered in `lang/*.lang`).

### 2. Displacement formula

```glsl
hdir = normalize(WIND_DIR.xz)
lean = hdir * 0.5 * |WIND_DIR| * heightWeight    // downwind lean (blocks)
sway = offset * windStrength                     // the pack's own sway, untouched
push = hdir_s * amp                              // sphere push, amp is below

worldPos.xz += sway + lean + push
worldPos.y  += -|lean| * 0.10                    // a little dip only

heightWeight: 0 → 1 for 1-block plants; 1 → 2 for the upper half of 2-block plants
```

With `|WIND_DIR| = 0` both `lean` and `push` vanish and the displacement is bit-identical to the untouched pack.

### 3. The wind-sphere math

Per sphere (`d = vertex − centre`, radius `R`, `x = |d|/R`, `dd = x − 1`):

```glsl
u    = |dd| / L
band = exp(-3u) * max(0, 1 - u*u)         // 1 on the surface; exactly 0 for |dd| >= L
infl = pow(band, falloff)                 // falloff = shell sharpness, higher = thinner
f    = (d / |d|) * strength * infl        // forces of several spheres add up as vectors

L    = clamp(spd * 0.35 / R, shell, 1.0)              // falloff band width (×R)
amp  = 1.6 * mag / (1.6 + mag),  mag = 0.5 * |f|      // soft knee → push (blocks)
```

Each of the three numbers solves exactly one problem:

| Quantity | Value | Solves |
|---|---|---|
| `L = spd × 0.35 / R` | distance the wind front travels in 0.35 s | the front crosses `L×R` blocks in exactly 0.35 s → **falloff time is independent of radius and speed** |
| `max(0, 1-u²)` | zero at `u ≥ 1` | **strictly 0** at the centre and outside → truly hollow, grass always returns to its original shape |
| `1.6·mag/(1.6+mag)` | asymptote 1.6 blocks | **no hard plateau** → stronger settings keep changing the result (it is not a `min`) |

`spd` = centre speed + radius change rate (frame delta + 0.15 s EMA on the Java side), i.e. a continuous quantity; `shell` and `falloff` come from the form parameters.
Every frame Java pushes the 8 nearest spheres as 65 uniforms (`wave{i}X/Y/Z/R/S/E/T/Spd` + `waveCount`, camera-relative), and the shader sums them.

### 4. Four hard constraints (break them and it breaks)

| Constraint | Symptom if violated |
|---|---|
| Add, never replace — never `mix` over the pack's own sway | grass snaps back the instant the wind passes |
| Wind direction must not enter the noise sampling coordinates | IterationRP's noise is advected by `timer × direction` with `timer` in the thousands of seconds; changing the wind then shifts the noise field → the whole field twitches |
| The lean is added in blocks, never multiplied by `windStrength` | the lean pulses with the gust noise and never matches Complementary's amplitude |
| Continuous quantities only: no per-tick velocities, no thresholds | 20 Hz steps → visible stutter |

---

## Building

You need **JDK 17** plus local BBS / Iris jars (not distributed with the repo): copy `local.properties.example` to
`local.properties` and fill in `bbs_jar=` and `iris_jar=` (or use the `BBS_JAR` / `IRIS_JAR` environment variables).

```bash
gradlew remapJar
```

The artifact lands in `build/libs/grasswave-1.0.1.jar`; drop it into `mods/`.

Environment: **Minecraft 1.20.1 · Fabric · BBS 2.7 · Iris 1.7.6**

### Checks (`tools/`)

```bash
python tools/verify_patch.py       # do the patch anchors still hit? (never modifies a source pack)
python tools/check_both_packs.py   # are both .gw files + Java + the installed jar in sync?
python tools/annotate_shots.py     # regenerate the annotated tutorial images in docs/images
```

---

## Known limitations

1. Wind-sphere data is **one frame late** (`RENDER_AFTER` runs after the terrain pass); invisible at 60 fps.
2. At most **8 spheres**. The number is written three times (Java, shader, both `.gw` files) — change all together.
3. The patch hooks the shaderpack's **existing** foliage branches (vanilla materials / `mc_Entity`). Plants added by mods or resource packs that don't use those branches won't move.
4. IterationRP ships with plant waving disabled; the patch **forces `WAVING_PLANTS` on** (otherwise the injected code isn't even compiled). `SHADOW_WAVING_PLANTS` stays off by default.
5. The patcher **does not reload the shader** for you — select the new pack in the shader menu afterwards.
6. The wind-sphere guides (3 rings + 3 axes) follow GrassWave's `show_guides`; they can optionally follow
   **BBS Cubed**'s "IRL" visibility toggle (`follow_irl_visibility`, on by default). Turn it off and only
   GrassWave's own switch matters; with Cubed absent the option has no effect.

---

## License

[MIT](LICENSE) © 2025 GrassWave

Development notes, dead ends and deeper technical details live in [`docs/DEVNOTES.md`](docs/DEVNOTES.md) (Chinese).
