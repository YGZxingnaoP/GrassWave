# 风箱（WindRegionForm）方案

新增一个 Form：「风箱」。框定一块风箱，风箱内按指定方向吹风；风箱外不受影响。

- 形状：**方状**（长方体）/ **球状**（椭球）。两种都用三个半长 `HX/HY/HZ` 自由调尺寸。
- 风向：`D = (dx,dy,dz)`，长度就是强度，三分量都可调（水平 / 竖直 / 斜向）。
- 模式：一个开关 `replace`。关 = 叠加，开 = 替换。
- 扩散：`spread`（格，可正可负）控制边界外的扩散或边界内的衰减。
- 数量：4 个风箱。与现有 8 个风球并存，互不影响。

风球（`WindSphereForm`）不改：径向、空心壳、永远叠加。

---

## 1. 形状与权重

`dd` = 归一化有符号距离（内部 <0、边界 0、外部 >0）：

```glsl
vec3  q  = (p - c) / H;                                  // H = (HX,HY,HZ)
float dd = box ? (max(max(abs(q.x), abs(q.y)), abs(q.z)) - 1.0)   // 方状：长方体
               : (length(q) - 1.0);                                // 球状：椭球
```

剖面与风球同一条曲线（`T` = `shell`，`spread` 见 §2）：

```glsl
float halfRef = min(H.x, min(H.y, H.z));      // 换算基准（格）
float k   = spread / max(halfRef, 1e-3);
float W   = max(T, 1e-3) + max(k, 0.0);       // spread>0：外扩后的宽度
float u   = abs(dd) / W;
float band = exp(-3.0 * u) * max(0.0, 1.0 - u * u);
float maskIn = (k < 0.0) ? smoothstep(0.0, min(1.0, -k), saturate(-dd)) : 1.0;
float prof = pow(band, max(falloff, 0.5)) * maskIn;

float occ = 1.0 - smoothstep(0.0, max(T, 1e-3), dd);   // 占空：内部 1、外部 0
```

- 填充模式（默认）：`dd = min(dd, 0.0)` 后再算 → 内部 `prof = 1`（满风）。
- 壳模式：不钳 → 只有边界一圈（与风球手感相同）。
- `occ` 不参与 `maskIn` 与填充，只给替换模式当接管权重。

空槽位 `HX = 0`。shader 每风箱第一句：`if (rg{i}HX <= 0.001) return;`。

---

## 2. 扩散衰减 `spread`（格，-8~8，默认 0）

| 值 | 效果 |
|---|---|
| `0` | 与风球同一条曲线，边界外按 `band` 收尾 |
| `+2` | 风扩散到边界外 2 格才归零 |
| `-0.3` | 只有边界内侧 0.3 格弱化 |
| `-HX`（如 -3） | 整块从中心到边界渐变（中心最强、边界为 0） |

衰减陡峭程度由 `falloff` 控制，边界厚度由 `shell` 控制。三个参数合起来控制整条曲线。

---

## 3. 模式与重合

一个开关：`replace`。关 = 叠加（默认），开 = 替换。

```glsl
// 逐风箱累加（4 组展开）
vec3  Fadd = 0, Fall = 0, Vrep = 0;
float occAdd = 0, occRep = 0;

if (叠加模式) { occAdd += occ; Fadd += D * prof; }
else          { occRep += occ; Vrep += D * GW_REGION_WIND_SCALE * occ; Fall += D * prof; }

float takeOver = saturate(occRep) * (1.0 - saturate(occAdd));
Fadd += Fall * saturate(occAdd);

// 推力：球 + 所有叠加（含替换退化），只做一次软膝
vec3  f = GrassWaveForce(p) + Fadd;
float hl = length(f);
vec3  push = (hl > 1e-5) ? (f / hl) * (GW_PUSH_CAP * (lean * hl) / (GW_PUSH_CAP + lean * hl)) : vec3(0.0);
wave.xz += push.xz;
wave.y  += push.y - length(push.xz) * GW_DIP;

// 风向：只有替换模式改，接管比例 = takeOver
GetWindRawAt(pos) → mix(GetWindRaw(), Vrep, takeOver)
```

| 情况 | 结果 |
|---|---|
| 叠加 × 叠加 | 两风箱的 `D×prof` 相加，只做一次软膝 |
| 替换 × 替换 | `Vrep` 是**向量和**（两个 strength=1 重叠 ≈ 1.52 倍强度） |
| 替换 × 叠加 | `takeOver = 0` → 替换风箱退化成叠加，全局风向不被改 |
| 风球 × 风箱 | 球只加推力，不参与接管判定；替换只改包的风向向量 |

全局风只由包自己加一次。叠加模式只加一次 `push`；替换模式用 `mix` 换掉向量，不叠加。

---

## 4. 强度换算

```
strength = 1 的风球球面推力 ≈ 0.38 格 ≈ 全局风向量的长度 0.76
```

替换模式风箱向量长度取 `0.76 × strength`，常数 `GW_REGION_WIND_SCALE = 0.76`。
同一个 `strength` 数字，在风球、叠加、替换三处手感一致。

---

## 5. uniform（新增 53 个，现有 65 个 `wave{i}*` 不动）

| uniform | 含义 |
|---|---|
| `rg{i}X/Y/Z` | 风箱中心（相机相对） |
| `rg{i}HX/HY/HZ` | 三个半长（格）。0 = 空槽位 |
| `rg{i}DX/DY/DZ` | 风向量 = `normalize(dir) × strength` |
| `rg{i}E` | 锐度（`falloff`） |
| `rg{i}T` | 壳厚 / 软边（`shell`） |
| `rg{i}S` | 扩散（`spread`，可负） |
| `rg{i}M` | bit0 方状、bit1 填充、bit2 替换 |
| `regionCount` | 有效风箱数（≤4） |

`i = 1..4`，13 × 4 + 1 = **53**。

---

## 6. Form 字段

| 字段 | 类型 | 范围 | 默认 | 说明 |
|---|---|---|---|---|
| `box` | `ValueBoolean` | 球 / 方 | 方 | `M.bit0` |
| `halfX/halfY/halfZ` | `ValueFloat` | 0.25–64 | 3/3/3 | 三个半长，两种形状都用 |
| `dirX/dirY/dirZ` | `ValueFloat` | -8–8 | 1/0/0 | 风向量，长度 = 强度 |
| `fill` | `ValueBoolean` | 填 / 壳 | 填 | `M.bit1` |
| `replace` | `ValueBoolean` | 叠加 / 替换 | 叠加 | `M.bit2` |
| `shell` | `ValueFloat` | 0.02–1 | 0.30 | 边界软边 |
| `falloff` | `ValueFloat` | 0.1–8 | 1.5 | 衰减陡峭度 |
| `spread` | `ValueFloat` | -8–8 | 0 | 扩散 / 内衰（格） |

位置与缩放取 `form.transform`（可打关键帧）。v1 不支持旋转。

编辑面板（全中文）：

```
形状       [球状 | 方状]
半长 X 3.00   Y 3.00   Z 3.00
风向 X 1.00   Y 0.00   Z 0.00
局部替换   [关 | 开]
风箱       [填充 | 壳]
软边       0.30
锐度       1.50
扩散       +0.00
[+X] [-X] [+Y] [-Y] [+Z] [-Z] [归零]
```

---

## 7. 图标

`tools/gen_region_icons.py` 生成，16×16，与风球图标同一套配色（深蓝描边 + 青蓝渐变 + 白箭头）：

| 文件 | 内容 |
|---|---|
| `assets/grasswave/textures/icons/wind_region_box.png` | 方形 + 右向箭头 |
| `assets/grasswave/textures/icons/wind_region_sphere.png` | 圆形 + 右向箭头 |

`getIcon()` 与 `renderInUI()` 都按 `box.get()` 返回对应图标。
`GrassWaveClient.registerIconAssets()` 现在只释放一个图标，改成循环释放这两个。

---

## 8. 参考线

| 形状 | 画法 |
|---|---|
| 方状 | 12 条边，用 `WindSphereGuideRenderer.axis()`；三条过中心轴（±HX / ±HY / ±HZ） |
| 球状 | 三个正交椭圆环：环上点按 `(HX·s, HY·c, 0)` 等三组算（管粗不变，只有环变成椭圆）；三条轴同上 |
| 风向 | 中心出发一根杆 + 箭头，长度 = `min(HX,HY,HZ)`；替换模式加亮 |

颜色黄绿 `(0.75, 0.95, 0.55)`。

可见性沿用现有规则：`guides()` && `!isPicking()` && `!isIrisShadowPass()`；世界内再 `&& guideVisible()`；Iris 开启时走 `WindSphereGuideOverlay.defer/flush`。

---

## 9. 两份补丁的改动

### Complementary

| 位置（v33 行号） | 改动 |
|---|---|
| `windControl.glsl:38` | `WIND_DIR_*` 收进 `GetWindRaw()` |
| `windControl.glsl` 新增 | `GetWindRawAt(pos)`、`GetWindVectorAt(pos)` |
| `ApplyWindToWave` :62 | 加 `vec3 pos`，内部用 `GetWindVectorAt(pos)` |
| `ApplyWindToWave` :86 | `WIND_DIR_Y` → `GetWindRawAt(pos).y` |
| 调用点 :287 / :298 | 传 `playerPos.xyz + cameraPosition.xyz` |
| `grasswave.glsl` `GrassWaveForce` :192 | 加 `GrassWaveRegionForce(p)` |
| `GrassWaveApply` :213 | `f.xz` → 3D；`push.xz` / `push.y` 分开；dip 用 `length(push.xz)` |

### IterationRP

| 位置（v33 行号） | 改动 |
|---|---|
| `WindControl.glsl:58` | `WIND_DIR_*` 收进 `GetWindRaw()` |
| `GetWindVector` :64 / `FoldOffsetToWind` :81 / `GetWindLean` :103 / `GetWindSwayDir` :115 / `GetWindLift` :127 | 都加 `vec3 pos` 参数 |
| `WindControl.glsl:125` | `WIND_DIR_Y` → `GetWindRawAt(pos).y` |
| 调用点 :321 / :363 / :367 / :380 | 传 `worldPos.xyz` |
| `GrassWavePush` :250 | `+ GrassWaveRegionForce(...).xz` |
| 注入块 :380 之后 | 加一行 `worldPos.y += regionF.y * heightWeight * windFade;` |

两包都要 `@version 34`，`Patcher.VERSION = 34`。

**坐标空间**（已验证）：Complementary 用 `playerPos.xyz + cameraPosition.xyz`，不能用 `worldPos`（它被 `*0.5` 改过）；IRP 用 `worldPos.xyz`（`WavingPlants.glsl:44` 之后是绝对坐标）。风箱一律 `绝对 − cameraPosition`。

---

## 10. Java 文件

| 文件 | 内容 |
|---|---|
| `client/render/GuideGlState.java` | 新增。GL 状态机唯一实现（capture / applyDrawing / restore） |
| `form/WindRegionForm.java` | 新增。字段见 §6；双图标 `getIcon()` |
| `wave/RegionRegistry.java` | 新增。照 `WaveRegistry`；`endFrame` 里做相机相减、取最近 4 个 |
| `client/wave/FilmWindCollector.java` | 加 region 分支：中心 + `transform.translate`，半长 × `transform.scale` |
| `mixin/CustomUniformsBuilderMixin.java` | 追加 52 个 `rg*` + `regionCount` |
| `client/render/WindRegionGuideRenderer.java` | 新增。盒边 / 椭球环 / 箭头 |
| `client/render/WindRegionFormRenderer.java` | 新增。可见性四道门照 `WindSphereFormRenderer:36` |
| `client/ui/UIWindRegionForm*.java` | 新增。面板见 §6 |
| `GrassWaveClient.java` | 注册 form + renderer；图标改成循环释放两个 |
| `GrassWaveClientAddon.java` | sections / editors 注册 |
| `WindSphereFormSection.java` | `initiate()` 里加「风箱」 |
| `l10n/GrassWaveL10n.java` | 新文案 |
| `patches/*.gw`、`Patcher.java`、`check_both_packs.py` | §9 + 校验项 + `@version 34` |

---

## 11. 里程碑

| | 内容 | 验收 |
|---|---|---|
| M0 | 抽 `GuideGlState`、注释压到 ≤15%、复查死代码 | 行为不变 |
| M1 | Form + Registry + uniform + 线框 + 图标 + 面板（不改 `.gw`） | 能放能调参；线框按形状正确；`regionCount=0` 与现状逐位一致 |
| M2 | Complementary：叠加 + 扩散 + 两种形状 | 风箱内被推、风箱外不动；`spread` 正负生效 |
| M3 | Complementary：替换 + 重合规则 | §12 的 4 条重合结论全过 |
| M4 | IRP 同步（含 y 向） | 两包表现一致 |
| M5 | 收尾：版本 1.1.0、文档、脚本、安装 | 脚本全绿，mods 里只有一个 jar |

M2 之后每次都要重打补丁并重新选光影。

---

## 12. 验收

1. 方状 5×3×5、`(1,0,0)`、填充叠加：盒内草横向被推，盒外恢复原包。
2. 球状 `HX/HY/HZ = 5/2/5`：形成扁椭球，风只在该椭球内。
3. 球状 `5/5/5` 与 `2/8/2` 分别验证正球与细长椭球，边界与线框一致。
4. 打开替换：盒内顺 +X 稳定倒伏但仍往复摆动，盒外全局风不变。
5. 风向 `(0,1,0)`：草尖抬起。`(1,0.5,-1)`：合成方向与箭头一致。
6. 切「壳」：边界一圈受力，中心不受力。
7. 关全局风 + 替换：风箱内仍有风。
8. `WIND_DIR_Y = 0` + 风箱 `(0,1,0)` + 替换：草尖抬起。
9. `spread = +2` 风溢出 2 格；`-3` 时中心强边界弱；`0` 时边界外立即归零。
10. 叠加 × 叠加：力和，全局只加一次。
11. 替换 × 替换：重心区更强（向量和）；反向时减弱。
12. 替换 × 叠加：全局风向没被改，两个推力都在。
13. 风球 × 替换区：球推力照旧，风向被接管。
14. 关键帧把 `scale` 0.2 → 3：风箱随之长大。
15. 关 `show_guides` 线框消失风照旧；Cubed 关「IRL」线框消失。
16. Iris 关 / 开都能看见线框；阴影 pass 无几何。

---

## 13. 参考代码位置

| 文件 | 位置 |
|---|---|
| `form/WindSphereForm.java` | 字段 :37-40、`ICON` :35 |
| `wave/WaveRegistry.java` | `submit` :67、`endFrame` :91、相机相减 :102 |
| `client/wave/FilmWindCollector.java` | `onFilmRender` :31、`collect` :41、`translate` :158 |
| `mixin/CustomUniformsBuilderMixin.java` | 循环 :60、`waveCount` :74 |
| `client/render/WindSphereFormRenderer.java` | `render3D` :36、`guide` :82 |
| `client/render/WindSphereGuideRenderer.java` | `renderPointSphere` :64、`axis` :170、`Gl` :231 |
| `client/render/WindSphereGuideOverlay.java` | `beginFrame` :47、`defer` :56、`flush` :92 |
| `mixin/GameRendererGuideMixin.java` | :27、:44 |
| `client/GrassWaveSettings.java` | `guideVisible` :49 |
| `client/ui/WindSphereFormSection.java` | `initiate` :29、`getCategories` :36 |
| `complementary.gw` | :45 :62 :86 :192 :213 :321 |
| `iterationrp.gw` | :64 :81 :103 :115 :127 :224 :250 :363 :371 :380 |
| 打好包真值 | `...GrassWave/shaders/lib/materials/materialMethods/wavingBlocks.glsl` :43/:52/:62/:67；`.../IterationRP.../Lib/IndividualFunctions/WavingPlants.glsl` :35/:44 |

---

## 14. 已踩的坑

1. `Draw.fillBoxTo` 把方向的 Z 分量镜像（实际方向 `(x,y,−z)/len`）。线框一律用 `WindSphereGuideRenderer.axis()`。
2. `GetWindVector()` 返回的 `vec4` 丢了 Y 的正负号；lift 必须改读 `GetWindRawAt(pos).y`。
3. Mixin `@At` target 的 `MatrixStack` 必须写 `net/minecraft/client/util/math/MatrixStack`，漏 `.math` 会静默失效（查 refmap 的 `method_3188`）。
4. `FormRenderingContext.color` 是 `int`。
