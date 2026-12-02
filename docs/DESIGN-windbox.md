# 风箱（WindRegion / 「风区」Form）设计方案

> 状态：**方案稿 v0.2，未实现**。本文只描述设计，不含代码改动。
> 目标：在 BBS 里放一个「风箱」，**框定一块区域**（球状 / 方状，大小可自由调），
> 区域内沿 **任意方向（x/y/z 三分量）** 吹风；可以当伪装（disguise）挂在演员上。

## v0.2 修订：v0.1 错在哪

| # | v0.1 的说法 | 实际（重读源码后） | v0.2 |
|---|---|---|---|
| 1 | 把「体内/表面」当成唯一的模式轴 | 要的是 **叠加 / 替换**（跟包自己的全局风怎么结合），填充与否是另一根轴 | 拆成两个正交开关：`填充/壳` × `叠加/替换` |
| 2 | 区域用新的 `smoothstep(-d/edge)` 权重 | 那就**不是**"和原来效果一样"——形状曲线、软膝、压弯下沉全变了 | 区域权重 = **风球那条一模一样的曲线**，只换 `dd` 的来源 |
| 3 | 替换模式 = `mix(wave.xz, dir*amp, w)` 硬替 | 包自己的"替换"是 `ApplyWindToWave()`：**保留顺风往复摆动、只收窄侧风**。硬替 = v24 那个"草被压死 / 啪地弹回"的老 bug | 替换模式 = **复用包自己的风向解算**，把区域向量喂进 `GetWindVector()` 那条通路 |
| 4 | 竖直风是最难/风险最高的一块 | IRP 本来就有 `GetWindLift()`（竖直托举，单位格）；Complementary 的 `wave.y` 自带高度剖面 | 替换模式下 y 向**自动免费**；叠加模式只需一行显式 y |
| 5 | 每区域 16 float（含四元数）、64 个新 uniform | v1 不需要四元数（轴对齐），也不需要单独的 edge/模式 float | **12 × 4 = 48 + regionCount = 49 个** |
| 6 | 双包流程"大致相同" | 两包全局风机制**同构但签名不同**，注入点必须逐个点名 | §5 给出两份包各自的精确锚点 + 逐行 diff |

核心一句话：

> **风箱 = 「区域化的全局风」+「可选的额外推力」。**
> - **叠加模式**：在包原有表现之上额外加一份推力 —— 就是风球现在做的事（v25+ 的"只加不改"）。
> - **替换模式**：把该区域内的**风向向量**换成风箱的向量，交给包**原有**的风向解算去执行
>   → 顺风倒伏、侧风收窄、垂直托举、树叶摆动全部自动"和原来效果一样"。
> - 两种模式下，区域外都**逐位等于**现状（`occ = 0` ⇒ 加 0 / mix 权重 0）。

---

## 1. 需求 → 技术项

| 用户的话 | 技术项 |
|---|---|
| 「框定一个范围」 | 区域 SDF：球 / 盒；区域内受控，区域外完全不受控 |
| 「球状 / 方状」 | `形状 = 球 \| 盒`（同一个 SDF，分支一次） |
| 「自由调整大小」 | 盒：三个半长 `HX/HY/HZ`；球：半径 `R`；再乘 `transform.scale`（可打关键帧） |
| 「xyz 方向吹风」 | 风向量 `D = (dx,dy,dz)`，长度 = 强度；三分量都能调 ⇒ 斜向、纯竖直都行 |
| 「叠加 / 替换」 | 叠加：额外推力；替换：区域内换掉风向向量（复用包里那套解算） |
| 「和原来效果一样」 | 权重曲线 = 风球曲线；替换模式 = 包自己的投影公式；强度单位统一（§4.3） |
| 「全局照样是全局」 | 区域外所有函数原样返回（`occ = 0` 严格无操作） |
| 「伪装」 | 注册成 BBS form（分类 / 编辑页 / 图标）；**本身不画任何几何**，只有参考线 |

---

## 2. 概念拆分：风球 vs 风箱

| | 风球 `WindSphereForm`（现有，不动） | 风箱 `WindRegionForm`（新） |
|---|---|---|
| 区域 | 球，空心壳 | 球 / 盒，**可填充**（默认填满） |
| 风向 | **径向** `(p - c)/\|p - c\|` | **固定方向** `normalize(D)` |
| 语义 | 重物落地那一圈冲击波 | 稳定的定向风场（走廊、门口、风机、上升气流） |
| 时间性 | 有波前速度 → 尾迹回落 | 稳态（`spd = 0` ⇒ `L = shell`，与静止的风球同一条曲线） |
| 结合方式 | 叠加（只加不改） | 叠加 **或** 替换 |

> 两者**共用**：`band` 剖面、`L = clamp(spd·τ/R, shell, TAIL_MAX)`、`pow(band, e)`、
> `GW_PUSH_CAP` 软膝、`GW_DIP` 压弯下沉、`lean` 量纲、`heightWeight` 高度剖面。
> 差别只有两个：`dd` 从哪来、方向是径向还是固定。这就是"逻辑很像"的准确含义。

---

## 3. 形状与权重（**与风球同一条曲线**）

### 3.1 归一化有符号距离 `dd`

风球：`dd = |p - c| / R - 1`（`-1` 球心、`0` 球面、`>0` 球外）

风箱把 `dist/R` 换成归一化坐标：

```glsl
/* 盒 */
vec3  q  = (p - c) / H;                              // H = 三个半长
float dd = max(max(abs(q.x), abs(q.y)), abs(q.z)) - 1.0;

/* 球 */
float dd = length(p - c) / H.x - 1.0;
```

两者 `dd` 的值域、边界位置、符号完全对应 ⇒ **后面的 `L / shell / band / e` 一行都不用改**。

**★ 空槽位必须防除零**：`WaveRegistry.endFrame` 对没用到的槽位写 `radius = 0`（风球靠
`r <= 0.001` 在 shader 里早退）。区域是除法 `(p-c)/H`，所以 shader 里必须先
`if (rg{i}HX <= 0.001) return 0.0;` 再算，否则 H=0 时会出 inf/NaN 污染整帧。

### 3.2 剖面（与风球逐字相同）

```glsl
float T = max(shell, 0.001);                          // 风箱稳态：spd = 0 ⇒ L = shell
float u = abs(dd) / T;
float band = exp(-3.0 * u) * max(0.0, 1.0 - u * u);   // ★ 完全照抄
float prof = pow(band, max(falloff, 0.5));            // ★ 完全照抄
```

- **壳模式**：直接用 `prof` → 边界一圈最猛、中心和远处为 0（= 风球的空心壳，只是换了形状）。
- **填充模式**：`float d2 = min(dd, 0.0);` 再对 `d2` 算同一条曲线
  → 内部 `dd ≤ 0 ⇒ u = 0 ⇒ band = 1`，**区域内满风**；边界外仍按 `exp(-3u)(1-u²)` 衰减。
  ★ 关键：**没有换曲线**，只是把内部 `dd` 钳到 0，所以"吹起来的手感"和风球一致。

### 3.3 参与度 `occ`（给"替换"用）

```glsl
float occ = 1.0 - smoothstep(0.0, T, dd);             // 内部 = 1，出边界 T 距离内平滑到 0
```

`prof` 管"推多大"，`occ` 管"这块地方归不归我管"。两者在边界都连续 → 替换模式不会有硬拐点。

---

## 4. 两种结合方式

### 4.1 叠加模式（默认）

```glsl
vec3 f = GrassWaveForce(p) + GrassWaveRegionForce(p);   // ★ 只加这一项
float hl = length(f);                                    // 由 vec2 提升为标量
if (hl < 1e-5) return wave;
float amp  = GW_PUSH_CAP * (lean * hl) / (GW_PUSH_CAP + lean * hl);
vec3  push = (f / hl) * amp;
wave.xz += push.xz;
wave.y  += push.y - length(push.xz) * GW_DIP;           // ★ y 向落地；dip 只看水平
```

- 与风球**共用**软膝与 dip ⇒ 同样的 `strength` 数字，两个 Form 手感一致。
- ★ 注意：**不能**照抄风球"丢弃 `f.y`"的做法。风球丢 `f.y` 是因为径向力的 y 分量会把二格高植物一路往上顶（IRP 注释里写着的坑）；风箱的 `D.y` 是用户明确要的方向，必须落地：
  - Complementary：`wave.y += push.y`，后面 `× waveMult` 自动带高度剖面（叶尖动得多、根部不动）。
  - IRP：`worldPos.y += regionF.y * heightWeight * windFade`（与 `GetWindLift()` 同一行、同一量纲）。

### 4.2 替换模式

**不走上面那条推力通路**，而是把区域向量塞进包自己的风向解算。但要先做一件小事：
把 `WIND_DIR_*` 收敛成**唯一读取点**，否则一定漏（下面的"符号坑"就是漏出来的）。

```glsl
/* ① 原始向量：全包唯一读 WIND_DIR_* 的地方 */
vec3 GetWindRaw() { return vec3(WIND_DIR_X, WIND_DIR_Y, WIND_DIR_Z); }

/* ② 区域接管：区域内按 occ 加权混合，区域外原样返回 */
vec3 GetWindRawAt(vec3 pos) {
    vec3 g = GetWindRaw();
    if (regionCount < 0.5) return g;              // 严格无操作

    vec3  rv  = vec3(0.0);
    float occ = 0.0;

    // 4 组展开；rv 里存的是 rg{i}D（已乘强度）× GW_REGION_WIND_SCALE
    float o = RegionOcc1(pos); if (o > 0.0) { rv += vec3(rg1DX, rg1DY, rg1DZ) * GW_REGION_WIND_SCALE * o; occ += o; }
    /* ... rg2 / rg3 / rg4 同样 ... */

    if (occ <= 1e-5) return g;

    occ = min(occ, 1.0);
    rv /= max(occ, 1e-5);                         // 重叠区取加权平均，不会叠成"狂暴"

    return mix(g, rv, occ);                       // occ = 0 ⇒ 逐位等于 g
}

/* ③ 打包成包原本要的 vec4（保持现有下游代码形状不变） */
vec4 GetWindVectorAt(vec3 pos) { return PackWindVector(GetWindRawAt(pos)); }
```

**★ 符号坑（v0.1 会栽在这里）**：现有 `GetWindVector()` 返回的是
`vec4(hdir.x, hdir.z, 长度, 水平占比)` —— **Y 的正负号被丢掉了**。而两家包的 lift
（Complementary `complementary.gw:86`、IRP `iterationrp.gw:125`）都是**直接读 `WIND_DIR_Y`**。
所以替换模式必须让 lift 也改读 `GetWindRawAt(pos).y`，否则：
水平风接管成功、竖直风仍然是全局的 —— 用户看到的现像是"往上吹的区域没有反应"。

> 顺带一个好消息：扫描确认两份包里 `WIND_DIR_*` **只在这两处**被读
> （`GetWindVector()` + lift），收敛到 `GetWindRaw()` 之后覆盖率是 100%，不是"大概齐"。

之后**什么都不用改**：包里原有的

- Complementary：`ApplyWindToWave(wave, leanAmount)`（含它内部的 dip + lift）
- IRP：`FoldOffsetToWind` / `GetWindLean` / `GetWindSwayDir` / `GetWindLift`

会自动拿这个混合向量去算 —— 顺风往复摆动保留、侧风按 `WIND_CROSS_SCALE` 收窄、倒伏量随向量长度线性增长、竖直托举按原来那套走。**这就是"变向和吹风和原来效果一样"，而且是结构性保证，不是调参调出来的。**

> 反面教材写清楚：v24 曾经把风球做成 `mix(wave, 径向方向)` 直接替换 → 球一过 blend 归零，
> 草"啪"地弹回原样。替换模式之所以安全，是因为它替的是**向量**（连续量），
> 而不是**结果**（结果仍然是包自己算出来的往复摆动）。

### 4.3 强度单位统一（"效果一样"的最后一环）

现状三套量纲：

| 链路 | 公式 | 单位 |
|---|---|---|
| 全局风（两包一致） | `lean = WIND_LEAN_* (0.5 格) × 向量长度 × heightWeight × fade` | 格 |
| 风球推力 | `amp = 1.6·mag/(1.6+mag)`，`mag = 0.5·hl` | 格 |
| IRP 垂直托举 | `clamp(WIND_DIR_Y × 0.06, ±0.8)` | 格 |

- 两包已刻意把 `WIND_LEAN_BLOCKS` / `GW_IRP_PUSH_LEAN` 都定成 **0.5 格**，所以风球与全局风本来就是同一条线（IRP 注释原话："同一段曲线动画在两个包里看起来是一条线"）。
- 于是 `strength = 1` 的风球球面推力 ≈ **0.38 格** ≈ 全局风向量长度 **0.76** 的倒伏量。
- 替换模式里区域向量长度取 `0.76 × strength` ⇒ 同一个 `strength` 数字，在叠加 / 替换 / 风球三处看起来一致。

定义 `#define GW_REGION_WIND_SCALE 0.76`（唯一换算常数，与 `WIND_LEAN_*` 放一起，改一处即可校准）。

---

## 5. uniform 契约与两份包的精确 diff

### 5.1 新 uniform（`regionCount` + 4 组 × 12 float = 49 个）

名字一旦上线不能改（`.gw` 里逐字引用）：

| uniform | 含义 |
|---|---|
| `rg{i}X/Y/Z` | 区域中心（**相机相对** float，与 `wave{i}X..` 同一空间） |
| `rg{i}HX/HY/HZ` | 半长（盒）；球只用 `HX` = 半径 |
| `rg{i}DX/DY/DZ` | 风向量，**已乘过强度**（`normalize(dir)·strength`） |
| `rg{i}E` | 剖面锐度（同风球 `E`） |
| `rg{i}T` | 壳厚 / 软边（同风球 `T` = `shell`） |
| `rg{i}M` | 位标志：`bit0` 盒(1)/球(0)、`bit1` 填充(1)/壳(0)、`bit2` 替换(1)/叠加(0) |
| `regionCount` | 有效区域数 |

- v1 **轴对齐**（不支持旋转）：省 4 个四元数 float、省 4 次 quat 旋转，还能先用 AABB 拒绝测试早退。旋转留作 M5（+`rg{i}QX..QW`，49 → 65），届时参考线才允许转。
- 现有 65 个 `wave{i}*` **一个不动**。

### 5.2 Complementary（`complementary.gw`）

| 锚点（v33 行号） | 现状 | 改动 |
|---|---|---|
| `windControl.glsl` :38 | `vec3 raw = vec3(WIND_DIR_X, WIND_DIR_Y, WIND_DIR_Z);`（全包唯一读取点） | 提成 `GetWindRaw()`，:38 改成调它 |
| `windControl.glsl` 新增 | — | `GetWindRawAt(pos)` + `GetWindVectorAt(pos)`（§4.2） |
| `ApplyWindToWave` :62（`GetWindVector()` 在 :45） | 单参数，内部 `GetWindVector()` | 加 `vec3 pos`，内部改 `GetWindVectorAt(pos)` |
| `ApplyWindToWave` :86 | `float lift = clamp(WIND_DIR_Y * WIND_LIFT_SCALE, …);` | ★ 改 `GetWindRawAt(pos).y`（否则竖直风不接管） |
| 调用点 :287（`DoWave_Foliage` 内） | `ApplyWindToWave(wave, WIND_LEAN_FOLIAGE)` | 传 `playerPos.xyz + cameraPosition.xyz` |
| 调用点 :298（`DoWave_Leaves` 内） | `ApplyWindToWave(wave, WIND_LEAN_LEAVES)` | 同上 |
| `grasswave.glsl` `GrassWaveForce(p)` :192 | 8 个球 | `+ GrassWaveRegionForce(p)`（§4.1） |
| `GrassWaveApply(wave, p, lean)` :213 | `vec2 h = f.xz`；dip = `length(push)` | 3D 化：`hl = length(f)`、`push.xz/push.y` 分开、dip 只看水平 |
| 调用点 :321 | 不变 | 不变 |

> `DoWave_Foliage` 开头有 `worldPos.y *= 0.5;`（给噪声用的变形），所以**不能用 `worldPos` 做区域测试**，必须用 `playerPos.xyz + cameraPosition.xyz`。这一点 v0.1 没发现。

### 5.3 IterationRP（`iterationrp.gw`）

| 锚点（v33 行号） | 现状 | 改动 |
|---|---|---|
| `WindControl.glsl` :58 | `vec3 raw = vec3(WIND_DIR_X, WIND_DIR_Y, WIND_DIR_Z);`（全包唯一读取点） | 提成 `GetWindRaw()` |
| `WindControl.glsl` 新增 | — | `GetWindRawAt(pos)` + `GetWindVectorAt(pos)`（§4.2） |
| `GetWindVector()` :64 | 读 `GetWindRaw()`（改后） | 加 `pos` 重载 |
| `FoldOffsetToWind(offset)` :81 / 调用 :363 | 无 pos | 加 `pos`，调用传 `worldPos.xyz` |
| `GetWindLean(fallback, heightWeight, fade)` :103 / 调用 :367 | 无 pos | 加 `pos` |
| `GetWindSwayDir(fallbackDir)` :115 / 调用 :321 | 无 pos | 加 `pos` |
| `GetWindLift()` :127 / 调用 :380 | 无 pos，且 :125 直读 `WIND_DIR_Y` | 加 `pos`；:125 改 `GetWindRawAt(pos).y`（★ 竖直风接管） |
| `GrassWavePush(worldPos, heightWeight)` :250 | `vec2 f = GrassWaveForce(...).xz` | `+ GrassWaveRegionForce(...).xz`（叠加模式的水平部分） |
| 注入块 :371 之后 | — | 新增一行 `worldPos.y += regionF.y * heightWeight * windFade;`（叠加模式的竖直部分） |

### 5.4 坐标空间（已逐条核实，不是推测）

| 包 | 事实 | 证据 |
|---|---|---|
| Complementary | `playerPos.xyz + cameraPosition.xyz` = **绝对世界坐标**（与风球图元同一坐标） | 打好的 `wavingBlocks.glsl:62` 就是 `GrassWaveApply(wave, playerPos.xyz + cameraPosition.xyz, 0.5)` |
| Complementary | **不能**用 `worldPos` 做区域测试 | `DoWave_Foliage` 开头有 `worldPos.y *= 0.5;`（喂噪声的变形）→ y 向会错位一倍 |
| IRP | `WavingPlants.glsl:44` 的 `worldPos.xyz += cameraPosition.xyz;` 之后，块内 `worldPos` 就是**绝对世界坐标** | 该行在 `isLeaves \|\| abs(mc_Entity.x-7020) < 10.5` 分支内；我们的注入块（现 363~380 行）全在该行之后 |
| IRP | 块内 `dist`（:38）是在加 `cameraPosition` **之前**算的 = 相机相对距离，只用于 `windFade` | 同文件 |
| 两包 | `cameraPosition` 是相机真实世界坐标（float），所以 `绝对 − cameraPosition` = Java 侧的"相机相对"，与 `wave{i}X..` **完全同一空间** | 现有风球就是这么定位的，且工作正常 |

> 结论：区域 SDF 一律在「绝对坐标 − cameraPosition」里算，与风球 uniform 共用同一套数值，
> 不需要任何新的坐标管道。v0.1 这两条都只是猜，现在是实证。

---

## 6. Java 侧改动清单

| 文件 | 改动 |
|---|---|
| `form/WindRegionForm.java` | 新增。字段见 §7；`getIcon()` / `ICON`（16×16 png，`tools/gen_icon.py` 生成）/ `getDefaultDisplayName()` |
| `wave/RegionRegistry.java` | 新增。照 `WaveRegistry`：`beginFrame(相机)` / `submit(...)` / `endFrame(上限)` / `getRG*(i)`；相机相对 float、按距离取最近 4 个、`IdentityHashMap` 去重 |
| `client/wave/FilmWindCollector.java` | 加 `instanceof WindRegionForm` 分支：中心 = 实体插值位置 + `transform.translate`；半长 ×= `transform.scale`；风向量 = 表单方向 × 强度（**不旋转**，v1） |
| `mixin/CustomUniformsBuilderMixin.java` | 循环追加 12×4 个 `FloatCachedUniform("rg"+i+...)` + `regionCount`（写法与现有完全一致） |
| `client/render/WindRegionFormRenderer.java` | 新增。可见性判定照抄风球（`show_guides` / `isPicking` / 阴影 pass / editor 分支）；只画参考线，不画实体；不做拖拽手柄 |
| `client/render/WindRegionGuideRenderer.java` | 新增。盒 12 条 `Draw.fillBoxTo` 边 + 风向箭头；球复用 `WindSphereGuideRenderer`；填充模式可选极低 alpha 内壁（默认关） |
| `client/ui/UIWindRegionFormPanel.java` / `UIWindRegionForm.java` | 新增，见 §7 |
| `GrassWaveClient.java` | 注册 form + renderer |
| `GrassWaveClientAddon.java` | `RegisterFormSectionsEvent`（复用现有 `WindSphereFormSection`，在 `initiate()` 里再 `addForm(new WindRegionForm())` 或建第二个 `FormCategory`）+ `RegisterFormEditorsEvent` |
| `l10n/GrassWaveL10n.java` | 新参数文案（别再出现 `follow_irl_visibility` 那种裸键） |
| `patches/*.gw` | §5.2 / §5.3，`@version 34` |
| `client/patch/Patcher.java` | `VERSION = 34` |
| `tools/check_both_packs.py` | 新校验项：49 个 uniform 逐个存在、`GrassWaveRegionForce` / `GetWindVectorAt` / `GW_REGION_WIND_SCALE` 存在、`@version 34` |

**不需要改**：`WaveRegistry`、`GrassWaveOne`、`wave{i}*`、现有 guide 可见性规则、`GameRendererGuideMixin`（区域线框走同一套 defer/flush）。

---

## 7. Form 字段与编辑器面板

| 字段 | 类型 | 范围 | 默认 | 说明 |
|---|---|---|---|---|
| `box` | `ValueBoolean` | 球 / 盒 | 盒 | `M.bit0` |
| `radius` | `ValueFloat` | 0.25–64 | 3 | 球半径 |
| `halfX/halfY/halfZ` | `ValueFloat` | 0.25–64 | 3/3/3 | 盒半长，三向独立 = "自由调整大小" |
| `dirX/dirY/dirZ` | `ValueFloat` | -8–8 | 1/0/0 | 风向量，长度 = 强度 |
| `fill` | `ValueBoolean` | 填充 / 壳 | 填充 | `M.bit1`（默认填充 = "干涉区域内"） |
| `replace` | `ValueBoolean` | 叠加 / 替换 | 叠加 | `M.bit2`（默认叠加 = 不破坏全局风） |
| `shell` | `ValueFloat` | 0.02–1 | 0.30 | 壳厚 / 软边 `T` |
| `falloff` | `ValueFloat` | 0.1–8 | 1.5 | 锐度 `E` |

位置 / 缩放来自 `form.transform`（关键帧求值）；**v1 忽略旋转**。
面板（全中文，一行一个）：

```
形状      [球状 | 方状]
半径      3.00                       ← 球时显示
半长 X 3.00   Y 3.00   Z 3.00        ← 方状时显示
风向 X 1.00   Y 0.00   Z 0.00
方式      [叠加 | 替换]
区域      [填充 | 壳]
软边      0.30
锐度      1.50
—— 快捷 ——
[+X] [-X] [+Y] [-Y] [+Z] [-Z] [归零]
```

`[+Y]` 就是上升气流（切换成替换模式即等价于把全局 `WIND_DIR_Y` 在区域内调高），`[-Y]` 是下压。

---

## 8. 参考线

| 形状 | 画法 |
|---|---|
| 盒 | 12 条边，每条都用**我们自己**的方管 `WindSphereGuideRenderer.axis()`（不是 `Draw.fillBoxTo`，见下）；纵向边按需细分以免远处抖动 |
| 球 | 复用 `WindSphereGuideRenderer.renderPointSphere` |
| 风向 | 从中心出发一根杆 + 箭头，长度 = 归一化方向 × `min(半长)`；替换模式箭头加亮（表示"接管全局风"），叠加模式半亮 |
| 区域填充 | 可选（默认关）：内壁 alpha 0.04 |

**★ 盒的边千万不要用 `Draw.fillBoxTo`**：那个函数把方向的 **Z 分量镜像**了
（数学推导 + 数值验证见 §13.4），用它画 Z 向的边会直接戳到框外面 ——
v1.0.1 里"球参考线有一根线画到球外"就是这个 bug。自写版本 `axis()` 已经过数值验证，
盒子和球共用同一套，线粗 / 透明度也统一。

颜色建议：区域用**黄绿** `(0.75, 0.95, 0.55)`，与风球的青蓝（吹）/ 橙红（吸）区分开，一眼能看出是哪种风。
可见性完全复用：`show_guides()` && `!isPicking()` && `!isIrisShadowPass()`，`ENTITY/MODEL_BLOCK` 时再 `&& guideVisible()`（含 Cubed 联动）；Iris 开启时同样走 `defer/flush`。

---

## 9. 限制与取舍

| 项 | 决定 | 理由 |
|---|---|---|
| 区域数量 | 4（`MAX_REGIONS` + `.gw` 的 `#define GW_REGION_COUNT 4`） | uniform 预算 + 片元 ALU；4 个够做"走廊 / 屋子 / 风机" |
| 与风球共存 | 各自独立计数（8 球 + 4 区） | 不动 v33 行为 |
| 排序 | 与风球一致：按距相机最近取 N | 一致的心智模型 |
| 旋转 | v1 不支持（参考线也只画轴对齐） | 省 16 个 uniform、省 4 次 quat 旋转、能 AABB 早退；避免"线框转了但风没转"的 WYSIWYG 坑 |
| 椭球 | 不做 | 盒 + 三向半长已覆盖大部分需求；椭球可由盒近似 |
| 拖拽手柄 | 不做（与现有决定一致） | `isPicking()` 直接 return；尺寸靠 trackpad / transform gizmo |
| 精度 | 中心相机相对 float | 与现有 uniform 同一空间；远处 / 大区域不抖 |

---

## 10. 里程碑（每步可单独验证）

| | 内容 | 验收 |
|---|---|---|
| **M1** | Form + RegionRegistry + uniform 注入 + 参考线 + 编辑页（**不改 .gw**） | 游戏不崩；能放、能选中、能调参；线框正确；`latest.log` 有新的 uniform 注入行；Iris 开着也能看见线框 |
| **M2** | `complementary.gw`（`@version 34`）**只做叠加模式** | 盒内草地被匀速推倒、盒外完全不动；`show_guides` 关掉线消失但风还在；与风球同屏互不影响 |
| **M3** | `complementary.gw` 加**替换模式** | 区域内草被"接管"成定向摆动（仍有往复），区域外全局风照旧；边界处平滑过渡、无回弹 |
| **M4** | `iterationrp.gw` 同步（叠加 + 替换），含 y 向 | IRP 下水平/竖直/斜向都成立；竖直是"叶尖抬起"而不是整株平移；两包同一段曲线看起来一致 |
| **M5** | 打磨：旋转（quat）、箭头、快捷按钮、l10n、`check_both_packs.py` 新校验、DEVNOTES | 68 → 约 95 项全过 |

> M2~M5 都要在设置页重打一次补丁并重新选光影（补丁器不自动重载）。
> **v34 之后所有用户都必须重打**（与 v1.0.1 不同）。

---

## 11. 验收清单

1. 方状风箱 5×3×5、风向 `(1,0,0)`、填充 + 叠加：盒内草横向被推，盒外立刻回到原包摆动。
2. 同参数切「替换」：盒内草改成顺 +X 的稳定倒伏 **但仍然有往复摆动**（不是一坨死草），盒外全局风不变。
3. 风向改 `(0,1,0)`：草尖抬起 / 变蓬松（替换模式等价于区域内把 `WIND_DIR_Y` 调高）。
4. 风向 `(1,0.5,-1)`：合成方向与箭头一致。
5. 切「壳」：从"满区推"变成"边界一圈扫过去"，盒中心不再受力（= 风球手感）。
6. 关闭全局风（`WIND_DIR_*` 全 0）+ 替换模式：区域内仍有风（说明区域向量真的进了 `GetWindRawAt`）。
6b. 全局风 `WIND_DIR_Y = 0`，区域风向 `(0,1,0)` + 替换模式：区域内草尖**抬起**（证明 lift 也吃到了区域向量，没被符号坑漏掉）。
7. 用关键帧把 `scale` 从 0.2 打到 3：风区从小长大，风场范围随之长。
8. 两个风箱重叠：替换模式下取加权平均（不是双倍）；叠加模式下力相加不抖。
9. 与 8 个风球同屏：互不影响，F3 帧率无明显变化。
10. `regionCount = 0`（没有风箱）时，画面与 v33 **逐位一致**（对比截图 / 录屏）。
11. 关 `show_guides`：线框全消失、风照旧；Cubed 关「IRL」：线框消失（`follow_irl_visibility` 开时）。
12. Iris 关/开都能看见线框；阴影 pass 无几何；连续 10 分钟不花屏、UI 不错位。

---

## 12. 风险

1. ~~替换模式会漏掉某些读 `WIND_DIR_*` 的地方~~ —— **已扫描消除**：两份包里 `WIND_DIR_*` 只有 2 处读取（`GetWindVector()` 与 lift 那一行），收敛到 `GetWindRaw()` 后覆盖率 100%。落地时仍需 `findstr /s WIND_DIR_` 复查一次（防止将来换包版本时被打回原形）。
2. **49 个新 uniform 必须逐字对齐**，错一个就是光影编译失败（Iris 会报红）。用 `check_both_packs.py` 兜住。
3. **填充模式下盒子插进地面**时，地面那圈草也会被推 —— 预期行为，文档写清；真要"只推地面以上"再加 `Y 下限` 字段。
4. **4 个区域是硬编码**，要改就得同时改 Java 常量与 `#define`（和"8 个球写三处"同样的坑）。
5. 老片子不受影响（没有 `WindRegionForm` ⇒ `regionCount = 0` ⇒ 所有函数早退，逐位一致）。
6. 旋转要到 M5 才支持；期间用户若旋转 form 会发现线框与风都**不转**（不是只转一个），需要文档显式说明。
7. `DoWave_Foliage` 里 `worldPos.y *= 0.5` 的变形提醒：任何"用 worldPos 做区域测试"的写法都会在 y 方向错位，必须用 `playerPosition + cameraPosition`（§5.2 已固定）。

---

## 13. 参考代码索引（写代码时照这个找，别重新调研）

> 行号以 **v1.0.1 / 补丁 v33** 为准，会随改动漂移；**按「文件 + 方法名」搜**最可靠。

### 13.1 我们自己的代码（现状基线）

| 文件 | 关键位置 | 为什么看它 |
|---|---|---|
| `form/WindSphereForm.java` | 字段 :37-40（radius/strength/falloff/shell）、`ICON` :35 | 新 Form 的字段风格 / 图标 |
| `wave/WaveRegistry.java` | `submit` :67、shell 兜底 :86、`endFrame` :91、**相机相减 :102（`X[i] = e.x - camX`）**、`getT` :164 | `RegionRegistry` 直接照抄结构；相机相对就在 `endFrame` 里做 |
| `client/wave/FilmWindCollector.java` | `onFilmRender` :31、`collect` :41、`frontSpeed` EMA :99、`translate` :158（读 `transform.translate`） | 加 region 分支；顺便看到"波前速度"对区域不需要 |
| `mixin/CustomUniformsBuilderMixin.java` | 循环 :60、`waveCount` :74 | 49 个新 uniform 照这个写 |
| `client/render/WindSphereFormRenderer.java` | `render3D` :36（shadow/picking/editor/world 四道门）、`guide` :82 | 新 renderer 直接复制这套可见性判定 |
| `client/render/WindSphereGuideRenderer.java` | `renderPointSphere` :64、`thickness` :84、`emit` :88、`ring` :110、**`axis` :170（自写方管）**、`Gl` :231 | 球参考线复用；盒边与箭头复用 `axis()` + `Gl` 状态机 |
| `client/render/WindSphereGuideOverlay.java` | `beginFrame` :47、`defer` :56、`flush` :92 | 区域的 Iris 延迟绘制**直接复用**，不要写第二套 |
| `mixin/GameRendererGuideMixin.java` | `beginGuideFrame` :27、`flushGuideOverlay` :44 | 帧边界钩子，已就绪 |
| `client/GrassWaveSettings.java` | `guideVisible` :49 | 区域可见性沿用 |
| `client/ui/UIWindSphereFormPanel.java` | 面板行 :33-40 | 新面板的行 / `UIValues.trackpad` 写法 |
| `client/ui/WindSphereFormSection.java` | `initiate` :29-34（建分类 + `addForm`）、`getCategories` :36-39 | 「风区」可以开新分类，也可以塞进同一分类；**只改这一个文件** |
| `client/compat/CubedCompat.java` | 全文件 | 反射 + 兜底的范式 |

### 13.2 两份补丁的锚点（`src/main/resources/assets/grasswave/patches/`）

| 文件:行 | 内容 |
|---|---|
| `complementary.gw:45` | `vec4 GetWindVector()` —— `WIND_DIR_*` 唯一读取点（前半） |
| `complementary.gw:62` | `vec3 ApplyWindToWave(vec3 wave, float leanAmount)` |
| `complementary.gw:86` | `float lift = clamp(WIND_DIR_Y * …)` —— `WIND_DIR_*` 唯一读取点（后半，符号坑） |
| `complementary.gw:192` | `vec3 GrassWaveForce(vec3 p)`（8 个球） |
| `complementary.gw:213` | `vec3 GrassWaveApply(vec3 wave, vec3 worldPos, float lean)` |
| `complementary.gw:257-260` | `#define WIND_DIR_X/Y/Z`（BBS 光影曲线选项） |
| `complementary.gw:321` | 唯一调用点 `wave = GrassWaveApply(wave, playerPos.xyz + cameraPosition.xyz, 0.5)` |
| `iterationrp.gw:64` | `vec4 GetWindVector()` |
| `iterationrp.gw:81` | `vec2 FoldOffsetToWind(vec2 offset)` |
| `iterationrp.gw:103` | `vec2 GetWindLean(vec2 fallback, float heightWeight, float fade)` |
| `iterationrp.gw:115` | `vec3 GetWindSwayDir(vec3 fallbackDir)` |
| `iterationrp.gw:127` | `float GetWindLift()`（内部 :125 直读 `WIND_DIR_Y`） |
| `iterationrp.gw:196` | `vec3 GrassWaveOne(...)` 与 comp 逐字同构 |
| `iterationrp.gw:224` | `vec3 GrassWaveForce(vec3 p)` |
| `iterationrp.gw:250` | `vec2 GrassWavePush(vec3 worldPos, float heightWeight)` |
| `iterationrp.gw:281-284` | `#define WIND_DIR_X/Y/Z` |
| `iterationrp.gw:371` | 推力注入点 `worldPos.xz += GrassWavePush(...)` |
| `iterationrp.gw:363-380` | 注入块 (1)~(6)，区域竖直风就加在 :380 之后 |

### 13.3 已打好包里可直接当"地面真值"看的文件

| 文件 | 关键行 | 用途 |
|---|---|---|
| `$INST/shaderpacks/ComplementaryUnbound_r5.9.3_IRLights_GrassWave/shaders/lib/materials/materialMethods/wavingBlocks.glsl` | :43 `DoWave_Foliage`、:52 `ApplyWindToWave`、:62 `GrassWaveApply`、:67 `DoWave_Leaves`、:76/:86 | 确认 `playerPos + cameraPosition` 才是真世界坐标；`worldPos` 被 `*= 0.5` 污染 |
| 同上 `shaders/lib/misc/windControl.glsl` | :38 `raw`、:62-91 `ApplyWindToWave` | 替换模式要喂向量的就是这里 |
| 同上 `shaders/lib/misc/grasswave.glsl` | :49-57 `GrassWaveOne`、:116-152 `GrassWaveApply` | 与 `.gw` 源一一对应 |
| `$INST/shaderpacks/IterationRP-Shaders-All-Versions-v0.8.26_GrassWave/shaders/Lib/IndividualFunctions/WavingPlants.glsl` | :35 函数、**:44 `worldPos.xyz += cameraPosition.xyz`** | 证明块内 `worldPos` 是绝对坐标 |
| 同上 `shaders/Lib/Programs/Gbuffers/Terrain_VS.glsl` | :54 计算 `worldPos`、:62 调用 | 坐标来源 |
| 同上 `shaders/Lib/IndividualFunctions/WindControl.glsl` | :58 `raw`、:81-97 `FoldOffsetToWind`、:103-112 `GetWindLean`、:115-124 `GetWindSwayDir`、:127-133 `GetWindLift` | 四个待加 pos 参数的函数 |

> `$INST` = `D:\HMCL\.minecraft\versions\BBS_studio`。这些副本的 `grasswave.marker` 里写着补丁版本
> （本机：Complementary 是 **v30**、IRP 是 **v33** —— 前者跟模组 v33 不一致，设置页会提示重打）。

### 13.4 踩过的坑（写代码前先读）

1. **`Draw.fillBoxTo` 会把方向的 Z 分量镜像。**
   `Angle.angle(x,y,z)` → `yaw = atan2(z,x)+90°`、`pitch = -atan2(y, √(x²+z²))`，
   再 `R_y(yaw)·R_x(pitch)` 把局部 +Z 转到方向，化简后实际方向是 **(x, y, −z)/len**。
   → X/Y 轴对、**Z 轴反**：从 (0,0,−r) 往 −Z 画到 (0,0,−2r)，表现为"一根线戳到球外面、球里却没有 Z 轴"。
   数值验证脚本：`build/tmp/verify_tube.py`（跑 `python build/tmp/verify_tube.py`，会同时对比自写版本）。
   **结论：所有方管/线框一律用 `WindSphereGuideRenderer.axis()`，不用 `Draw.fillBoxTo`。**
2. **`FormRenderingContext.color` 是 `int`**，不是 `Color`；参考线颜色要自己 `new Color(...)`。
3. **Mixin 的 `@At` target 描述符必须写全包名**：`MatrixStack` 在
   `net/minecraft/client/util/math/MatrixStack`（漏了 `.math` 时 Mixin AP 只重映射类名、
   不重映射方法名，refmap 出来是 `renderWorld` 而不是 `method_3188` → 注入静默失败）。
   改完务必打开 jar 里的 `grasswave-refmap.json` 检查 `method_3188`/`method_3192` 是否出现。
4. **BBS 设置项的标签键**：`<configId>.config.<categoryId>.<valueId>`（`-comment` 后缀），
   由 `UIValueFactory.getValueLabelKey()` 用 `BaseValue.getPathSegments()` 拼出来；漏注册就显示裸键名。
5. **IRP 的 `WavingPlants` 开头有 `worldPos.xyz += cameraPosition.xyz`**；
   而 Complementary 的 `DoWave_Foliage` 开头有 `worldPos.y *= 0.5` —— 两包的"世界坐标"入口完全不同，别拿一个的写法套另一个。

