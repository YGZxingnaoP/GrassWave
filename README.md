<div align="center">
  <img src="docs/images/banner.webp" alt="风吹草动 / WindStir" width="100%">
</div>

# 风吹草动！

[English](README.en.md) ｜ **中文**

---

> ### 作者的话
>
> 在很久很久以前的 BlockBuster 时代，似乎有一种被埋藏的技术：通过光影曲线的控制实现风向操控，
> 以草类方块的定向摆动体现。该技术的运用场景实际非常广泛，能做出各种有趣的花样。
> 但是至今的 BBS 时代似乎没有一个很好的实现和移植 —— 那么这个 BBS 插件或许能提供一些帮助。

---

## 效果

**WindStir!** · BBS + Iris 光影曲线控制风向，另加「风球」「风箱」两个 Form 做局部风

![演示](docs/images/demo.webp)

*约 3 秒实录：风球从落点向外推出一圈，草被压弯后回弹；全局风把整片草按风向压过去。*

---

## 功能列表

| | 功能 | 一句话说明 |
|---|---|---|
| 🌬️ | **全局风向** | 三条极坐标光影曲线 `WIND_YAW / WIND_PITCH / WIND_STRENGTH`，能打关键帧。转向全程不断风，方向、强度、二格高植物上段拉伸全可控 |
| 💥 | **风球 Form** | 一个球，只在球面附近推草。用来做落地冲击、爆炸、旋涡 |
| 🟩 | **风箱 Form** | 一块方盒或椭球，只在里面推草。可以各箱不同方向、不同强度 |
| 🔧 | **一键补丁** | 在 BBS 面板里点两下，把补丁打进你的光影包（源包只读，失败自动删副本） |
| 🎞️ | **纯 BBS 原生** | 风向是光影曲线，两个风是 Form —— 都能在时间轴上打关键帧，和镜头、角色一起出片 |

---

## 三步上手

### 1. 打补丁

BBS 设置 → `风球（GrassWave）` → 源包列表里点你的包 → 补丁列表里点对应的补丁 → **一键补丁**。

![补丁面板](docs/images/01-patch.webp)

① 源包列表（`shaderpacks/` 里所有包，原样列出，不猜名字）
② 补丁列表（括号里是它支持的最低光影版本）
③ 一键补丁 —— 成功会提示 `完成：xxx_GrassWave（光影菜单里选它）`

### 2. 换光影

光影菜单里选新出现的 `xxx_GrassWave`。**源包不会被改动**，随时可以重打或换包。

### 3. 开吹

#### A. 全局风：用光影曲线打关键帧

![光影曲线](docs/images/02-curves.webp)

① 时间轴上会出现四条曲线轨道：`Wind Yaw`（风向角）/ `Wind Pitch`（风倾角）/ `Wind Strength`（全局风强度）/ `太阳旋转`

- 选中「曲线」→「编辑关键帧」，即可动画化控制 `WIND_YAW / WIND_PITCH / WIND_STRENGTH`

* **极坐标参数（方向与强度解耦）**：`WIND_YAW` 控制水平风向（`-360° ~ 360°`，与 MC 朝向一致：`0° = +Z 南`，`90° = -X 西`，`180° = -Z 北`，`-90° = +X 东`），`WIND_PITCH` 控制垂直抬起/下压（`-90° ~ 90°`），`WIND_STRENGTH` 控制强度（`-10.0 ~ 10.0`，负值反向）
* 给 `WIND_YAW` 打关键帧反向（如 `0° → 180°`）时，风向沿圆弧顺滑旋转，**全程保持满风力，不会先归零再起风**
* `WIND_STRENGTH = 0.0` 时完全等于原版光影，一个像素都不差

#### B. Morph：风球和风箱awa

BBS 里 Form 是通过 Morph /「添加 Form」面板加的，风球和风箱都在那儿。

![Morph 分类](docs/images/06-morph.webp)

① 面板底部多出的「风球」分类（数字 2 = 里面有两个 Form）
② 两个图标：**蓝球是风球，蓝色箭头是风箱**

它们都是普通的 BBS Form：可以放到任意 actor 上、一个 actor 挂多个、每个都能打关键帧。

#### C. 风球：只在球面附近推草

![风球](docs/images/03-sphere.webp)

① 左侧表单列表里选中「风球」（图标是蓝球）
② 时间轴上是它的四个参数：`radius` / `strength` / `falloff` / `shell`，都能打关键帧

| 参数 | 默认 | 范围 | 说明 |
|---|---|---|---|
| `radius` | 3.0 | 0.25 ~ 64 | **半径**：球面到球心的距离，单位是格。**球心不推草**，只有靠近球面的一层推 |
| `strength` | 1.0 | -8 ~ 8 | **强度**：正数往外推，负数往里吸（做旋涡用负数）。数值越大，草被压得越远 |
| `falloff` | 1.5 | 0.1 ~ 8 | **衰减**：受力从球面往外掉到 0 的快慢。**数值越大，受力范围越窄**，只有贴球面一小圈会动；1.0 左右则整个受力带宽度内都很均匀 |
| `shell` | 0.30 | 0.02 ~ 1 | **球壳厚度**：受力带的最小宽度，单位是「半径的倍数」。0.3 = 至少覆盖球面内外各 0.3×半径。球飞得快时实际宽度会自动变大（回落时间固定 0.35 秒），这里填的是下限 |

半径从小改到大 = 一圈往外推出去的冲击波；给球的位置打关键帧 = 一条扫过去的风带。同时最多 8 个（设置页可调）。

#### D. 风箱：在一块方盒 / 椭球里吹

![风箱](docs/images/04-region.webp)

① 同一个「风球」分类里选中「风箱」（图标是蓝色箭头）
② 时间轴上是它的十个参数：`box` / `windYaw` / `windPitch` / `windStrength` / `localDir` / `fill` / `replace` / `shell` / `falloff` / `spread`

![风箱转角度](docs/images/05-region-rotated.webp)

① 左侧列表里放了两个风箱，各自带不同角度 —— 风箱会跟着 Form 的「变换」一起拖动、旋转、缩放

| 参数 | 默认 | 说明 |
|---|---|---|
| `box` | 开 | **方状**：开 = 长方体，关 = 椭球（椭球的三条轴可以不一样长） |
| `windYaw` / `windPitch` / `windStrength` | 0 / 0 / 0 | **极坐标风向**：`windYaw` 水平角（`-360° ~ 360°`）、`windPitch` 倾角（`-90° ~ 90°`）、`windStrength` 强度（`-10 ~ 10`，0 = 不吹，负值反向）。转向时沿弧线过渡，不经过 0 点停顿；面板底部提供 `+X/-X/+Z/-Z/+Y/-Y/归零` 快捷按钮 |
| `localDir` | 开 | **随箱旋转（局部风向）**：开 = 风向绑定在风箱局部坐标系，直接旋转 Form 即可带动风向丝滑转向；关 = 固定世界坐标方向 |
| `fill` | 填充 | 填充 = 整块空间都受力；关掉 = 只有边界一圈受力 |
| `replace` | 关 | 关：这块地额外加一份推力，全局风照旧。开：推力完全一样，另外把这块地里的**全局风向**换成箱子的方向（力度不变，只换方向）。全局风为 0 时开和关没有任何区别 |
| `shell` | 0.30 | **球壳厚度**：边界过渡带的宽度下限，单位是「半长的倍数」。0.3 = 边界内外各 0.3×半长 的范围里逐渐受力 / 逐渐消失。`fill` 开着时它决定边界**外侧**的过渡宽度；`fill` 关掉才是内外两侧对称的一圈 |
| `falloff` | 1.5 | **衰减**：过渡带里的下降速度。**数值越大，受力越贴着边界**，离开边界掉得越快 |
| `spread` | 0.0 | **扩散**：正数：风箱生效区域外延伸效果（方便过渡）。负数：向内收缩，即「从边界往里逐步减弱」，填 `-1` 时边界最弱、中心最强 |
| 尺寸 | — | **不在参数里**，用 transform 的「变换 → 缩放」。基准半长 3 格：scale 1/1/1 = 6 格见方；三个轴可以不等比，scale 5/2/5 = 10×4×10 的扁盒子 |

风箱外就是原包表现；风箱和风球可以共存（上限 4 个风箱）。开关 `局部替换` **不改变倾斜量**，只改变箱子里的顺风方向。

---

## 兼容的光影

| 光影包 | 补丁 | 最低版本 | 已验证 |
|---|---|---|---|
| Complementary（Unbound / Reimagined） | `complementary.gw` | **r5.5+** | r5.9.3 /  r5.8.1 |
| IterationRP（公共包） | `iterationrp.gw` | **v0.8.26+** | v0.8.26 |

* **不看包名，只看包内部结构**：补丁在固定相对路径里做逐字符锚点匹配，所以光影包或压缩包**随便改名都不会匹配失败**。
* **能和别的补丁共存**：补丁只替换包里**固定几行**、另外新增两个独立文件，不重写整份 shader。实测「已经打过 IRLights 的 Complementary」10 条锚点全中；IRLights 的 IRP 补丁只动 `lang/en_us.lang`、`shaders.properties` 和各个 `_FS`，与我们改的植被文件不重叠 —— 所以两者可以叠加（**先 IRLights，再本补丁**）。
* 换了新版本也能试着打：任何一条锚点没命中，补丁器会**删掉副本**并报出是哪一句 —— 不会留下看起来正常、其实半成品的光影包。
* 只有两种包打不上：① 已经是 `*_GrassWave` 副本（请选源包）；② 包里的植被代码已被别的**同类**改动改写过（例如旧的 `GrassWaving-test` 变体），那些行已经不存在了 —— 此时它会删掉副本并告诉你是哪一行，IRP 请用**原始公共包**。

---

## 主要实现原理

> 实现原理部分
> 感兴趣的可以康康awa

### 1. 对光影做的三处改动

| 改什么 | 怎么改 |
|---|---|
| 新增 `WindControl.glsl` | 把极坐标 `WIND_YAW / WIND_PITCH / WIND_STRENGTH` 解成三维风向量、`hdir`、强度与水平占比，转向不断风 |
| 替换位移与单顶点缓存 | 每顶点开头调用一次 `GrassWavePrepareRegion()` 缓存 4 个风箱的累加结果；草与树叶的世界位移由 `原摆动 + 顺风倒伏 + 风球 / 风箱推力` 组成（三项单位都是**格**） |
| 二格高植物上段 | 高度权重从「整段平移」改成 `0 → 1 → 2` 的直线，与 Complementary 的 `waveMult` 对齐 |

两个包的注入位置不同，落点数值刻意一致：

| | Complementary | IterationRP |
|---|---|---|
| 注入点 | `DoWave()` 预处理风箱，`DoWave_Foliage / DoWave_Leaves` 内施加全局风、风球与风箱梳理 | `WavingPlants()` 草与树叶分支均先 `GrassWavePrepareRegion()`，再逐项叠加摆动 / 倒伏 / 风球 / 风箱 |
| 倒伏量 | `WIND_LEAN_FOLIAGE(5.0) × 0.1` = **0.5 格** | `WIND_LEAN_BLOCKS` = **0.5 格**（树叶 ×0.8） |
| 竖直 | `-(\|倒伏\| + \|水平推力\|) × 0.10`，气流 `0.06/格` | 同左 |
| 采样点 | 位移之前的原始世界坐标，风箱 Y 取 `floor(y - 0.5)` | 同左（先存 `gwSamplePos` / `gwLeafPos` 再动 `worldPos`） |

`WIND_YAW / WIND_PITCH / WIND_STRENGTH` 能打关键帧，是因为 BBS 会把 `#define WIND_* 0.0 //[...]` 改写成真正的 uniform（选项名还必须在 `lang/*.lang` 里注册）。

### 2. 位移公式

```glsl
raw  = vec3(-sin(yaw)*cos(pitch), sin(pitch), cos(yaw)*cos(pitch)) * strength
raw  = GrassWaveWind(raw)                         // 替换风箱：水平面 SLERP 角度插值，反向不归零
lean = hdir * 0.5 * |raw| * heightWeight          // 顺风倒伏（格），全场
sway = offset * windStrength                      // 包自己的摆动，原样保留

push   = (f / |f|) * amp                          // 风球：矢量加法 + 软膝，封顶 1.6 格
combed = D * along + P * (cross * 0.35)           // 风箱：梳理方向（保留沿 D 的振荡）
cover  = clamp(profSum, 0, 1) * min(hRg, 1)       // 乘 min(hRg, 1) 消除零点侧风跳变
wave.xz = mix(wave.xz, combed, cover) + fRg.xz * 0.5 + push.xz   // 倒伏移出 mix，保持一次线性 prof

worldPos    += wave * heightWeight
worldPos.y  += -(|lean| + |水平推力|) * 0.10       // 只补一点下沉

heightWeight：单格植物 0 → 1；二格高上段 1 → 2
```

`WIND_STRENGTH = 0` 且 `waveCount = regionCount = 0` 时，着色器早退，位移逐位等于原版光影。

### 3. 风球的数学

单个球（`d = 顶点 − 球心`，半径 `R`，`x = |d|/R`，`dd = x − 1`）：

```glsl
u    = |dd| / L
band = exp(-3u) * max(0, 1 - u*u)         // 球面处 1；|dd| >= L 处严格 0
infl = pow(band, falloff)                 // falloff = 衰减指数，越大越集中
f    = (d / |d|) * strength * infl        // 多个球的 f 矢量相加

L    = clamp(spd * 0.35 / R, shell, 1.0)              // 受力带宽度（×R）
amp  = 1.6 * mag / (1.6 + mag),  mag = 0.5 * |f|      // 软膝 → 推力（格）
```

| 量 | 取值 | 作用 |
|---|---|---|
| `L = spd × 0.35 / R` | 波前 0.35 秒走过的距离 | 波前走完 `L×R` 格正好 0.35 秒 → **回落时间与半径、速度无关** |
| `max(0, 1-u²)` | `u ≥ 1` 处归零 | 球心与球外**严格 0** → 草一定回得到原样 |
| `1.6·mag/(1.6+mag)` | 渐近 1.6 格 | **没有硬平台** → 强度再大也还在继续变 |

`spd` = 球心速度 + 半径变化率（Java 侧帧差 + 0.15 秒平滑），是连续量。Java 每帧把离相机最近的 8 个球推成 65 个 uniform（`wave{i}X/Y/Z/R/S/E/T/Spd` + `waveCount`，相机相对坐标），shader 端求和。

### 4. 风箱的数学

每个风箱推 17 个 uniform（`rg{i}X/Y/Z/HX/HY/HZ/DX/DY/DZ/E/T/S/QX/QY/QZ/QW/M`）+ `regionCount`，共 4 个槽位。

```glsl
// 世界坐标 → 箱子局部坐标系（未旋转时 rot.w >= 0.99999 直接跳过四元数叉乘）
l = (rot.w < 0.99999) ? conj(rot) · (p - c) : (p - c);     q = l / h
ddRaw = box ? max(|qx|,|qy|,|qz|) - 1 : length(q) - 1
W     = T + max(k, 0)                                       // 过渡带宽度
maskIn = (fill && k < 0) ? ((ddRaw < 0) ? smoothstep(0, min(1, -k), -ddRaw) : 0) : 1
prof  = pow(exp(-3u) * max(0, 1-u*u), E) * maskIn           // 盒内 prof = 1；负 spread 盒外严格 0
occ   = fill ? ((1 - smoothstep(0, W, ddRaw)) * maskIn) : prof
fadd += dv * prof
```

箱子的中心、缩放、旋转通过反解 MC 相机视图矩阵得到：`E = V⁻¹ · M`（`V` 是相机视图矩阵，`M` 是 Form 实际渲染栈矩阵）。分解 3×3 基底时会执行 Gram-Schmidt 正交化并修正负缩放镜像（`det < 0`），保证四元数始终合法且只读不篡改。出屏超过 500ms 未渲染时，用 BBS 的 `FilmMatrices` 叠加 `form.transform` 兜底，保留完整平移与旋转。

**推力量级与全局风对齐**：

| | 全局风 | 风箱 | 风球 |
|---|---|---|---|
| 每单位强度 | `5.0 × 0.1` = **0.5 格** | `0.5 × \|dir\|` = **0.5 格** | 软膝，封顶 1.6 格 |
| 方向 | 极坐标 + 顺风梳理（侧向 ×0.35） | 极坐标/局部风向 + 同一套梳理（侧向 ×0.35） | 从球心向外 |
| 替换过渡 | — | 水平 XZ 平面角度球面插值（SLERP），180° 反向不归零 | — |

- **每顶点只采样一次风箱**：`GrassWavePrepareRegion` 在植被着色入口一次算完 4 个风箱的 `fadd / vrep / takeOver / profSum`，后续替换风向、水平倒伏、梳理、竖直气流全部复用缓存（IterationRP 由 7 次降为 1 次，Complementary 由 3 次降为 1 次）。
- **球和箱各自算推力再相加**，方向相反时不会互相抵消；风箱的水平倒伏量移出 `mix` 直接加，过渡带呈一次线性衰减，双包手感一致。
- **植物根部 Y 统一取 `floor(y - 0.5)`**：接缝处下段顶边与上段底边两枚重合顶点落到同一个根部，替换风向与推力全株一致、不断裂。
- **采样一律用位移之前的坐标**：避免 `位移 → 采样 → 更大位移` 的正反馈。

### 5. 关键约束

| 约束 | 违反后的表现 |
|---|---|
| 推力只**叠加**、绝不把摆动整段替换成常量 | 风一过草「啪」地弹回原样（梳理保留沿 `dir` 的投影且 `cover` 乘 `min(hRg, 1)`，过零亦连续） |
| 方向与强度用**极坐标 / SLERP** 解耦 | 笛卡尔 `(X,Y,Z)` 或线性 `mix` 反向切换时必然经过 `0`，导致风先停顿再反向起风 |
| 采样必须在**位移之前** | `位移 → 采样 → 更大位移` 的正反馈：上段越推越多、中间断开 |
| 根部 Y 必须 `floor(y - 0.5)`，不能用 `floor(y)` | 接缝两枚重合顶点相差 1 格 → `prof` 不同 → 两格高草从中间裂开 |
| 风向不进噪声采样坐标 | IRP 噪声靠 `timer × 方向` 推进（`timer` 几千秒），改风向 = 平移噪声场 → 整片草抽搐 |
| 倒伏量按「格」直接加，不乘 `windStrength` | 倒伏随阵风噪声一伸一缩，幅度也对不上 Complementary |
| 反解矩阵且**绝不原地修改四元数** | 原地 `conjugate()` 会篡改缓存并导致风箱旋转完全反向；负缩放未翻正会损坏四元数 |

---

## 构建

需要 **JDK 17**，以及本机的 BBS / Iris jar（不随仓库分发）：把 `local.properties.example` 复制成
`local.properties`，填好 `bbs_jar=` 和 `iris_jar=`（或用环境变量 `BBS_JAR` / `IRIS_JAR`）。

```bash
gradlew remapJar
```

产物在 `build/libs/grasswave-1.1.1.jar`，丢进 `mods/` 即可。

环境：**Minecraft 1.20.1 · Fabric · BBS 2.7 · Iris 1.7.6**

### 校验（`tools/`）

```bash
python tools/verify_patch.py       # 补丁锚点是否还命中（不修改任何源包）
python tools/check_both_packs.py   # 两份 .gw + Java + 已安装 jar 是否同步
python tools/check_shaders_static.py  # 打完补丁后的 GLSL 静态自检（定义顺序 / 括号 / 未定义函数）
python tools/annotate_shots.py     # 重新生成 docs/images 里的教学图（打红框）
```

---

## 已知限制

1. 风球 / 风箱的数据比画面**晚 1 帧**（`RENDER_AFTER` 在本帧地面画完之后跑），60fps 下无感。
2. 同时最多 **8 个风球**、**4 个风箱**；这些数字在 Java、shader、两份 `.gw` 里各写一次，改要一起改。
3. 补丁作用在光影包**原有**的植被分支上（原版材质 / `mc_Entity`）；模组或资源包自定义的植物如果不走这套分支，不会被吹动。
4. `IterationRP` 默认是关着植被摆动的，补丁会**强制打开** `WAVING_PLANTS`（否则注入的代码不进编译）；`SHADOW_WAVING_PLANTS` 保持默认关闭。
5. 补丁器**不会**自动重载光影，打完之后自己去光影菜单里选一次。
6. 参考线（风球的 3 个环 + 3 轴、风箱的 12 条棱 + 3 轴 + 箭头）跟随 GrassWave 的 `show_guides`；可选联动 **BBS Cubed** 的「IRL」可见性开关（`follow_irl_visibility`，默认开）。关掉它就只认 GrassWave 自己的开关；没装 Cubed 时这一项没有作用。
7. 风球 / 风箱的位置与旋转优先取渲染矩阵反解；Form 出屏超过 0.5 秒未渲染时，会自动用 `FilmMatrices` 叠加 `form.transform` 兜底，保留平移、旋转与缩放。
8. 风球是各向同性的：给风球做非等比缩放时，半径按三个轴的平均值算。

---

## 许可

[MIT](LICENSE) © 2025 GrassWave

开发过程、踩坑记录与更细的技术说明见 [`docs/DEVNOTES.md`](docs/DEVNOTES.md)。
