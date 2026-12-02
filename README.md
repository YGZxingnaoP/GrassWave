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

**WindStir!** · 让风真的吹过草原的 BBS 光影插件
*BBS + Iris 光影曲线风向控制 + 重物落地式「风球」冲击风*

![演示](docs/images/demo.webp)

*约 3 秒实录：风球从落点向外炸开一圈，草被压弯后回弹；全局风把整片草按风向压过去。*

---

## 功能列表

| | 功能 | 一句话说明 |
|---|---|---|
| 🌬️ | **全局风向** | 三个 BBS 光影曲线选项 `WIND_DIR_X / Y / Z`，可打关键帧。风向、强度、二格高植物的上段拉伸全部可控 |
| 💥 | **风球 Form** | 一个能摆、能打关键帧的空心球壳，只有贴着球面的一层推草 → 落地冲击波、爆炸、漩涡 |
| 🔧 | **一键补丁** | 列表里点两下，把补丁打进你的光影包（源包只读，失败自动删副本不留半成品） |
| 🎞️ | **纯 BBS 原生** | 风向是**光影曲线**，风球是 **Form**：都能在 BBS 时间轴上打关键帧，和镜头/角色一起出片 |

---

## 三步上手

### 1. 打补丁

BBS 设置 → `风球（GrassWave）` → 源包列表里点你的包 → 补丁列表里点对应的补丁 → **一键补丁**。

![补丁面板](docs/images/01-patch.webp)

① 源包列表（`shaderpacks/` 里所有包，原样列出，不猜名字）
② 补丁列表（括号里是它支持的最低光影版本）
③ 一键补丁 —— 成功会提示 `完成：xxx_GrassWave（光影菜单里选它）`

### 2. 换光影

光影菜单里选新出现的 `xxx_GrassWave`。**源包不会被改动**，随时可以重打/换包。

### 3. 开吹

#### A. 全局风：用光影曲线打关键帧

![光影曲线](docs/images/02-curves.webp)

① 时间轴上会出现四条曲线轨道：`Wind Direction X…` / `Wind Vertical (U…` / `Wind Direction Z…` / `太阳旋转`
② 选中「曲线」→「编辑关键帧」，就是给 `WIND_DIR_*` 打关键帧

* 三个值组成一个**向量**：方向 = 风吹向，长度 = 强度（超过 1 会继续加大倒伏/拉伸）
* 三个都填 0 = 完全等于原版光影，一个像素都不差
* 范围 `-10.0 ~ 10.0`，步长 `0.1`；`WIND_DIR_Y` 是上升/下压气流

#### B. 风球：重物落地式径向冲击风

![风球表单](docs/images/03-form.webp)

① 表单（伪装）面板底部多出「风球」分类 —— 扔进胶片就能用

![风球参数](docs/images/04-params.webp)

① 四个参数：`radius` / `strength` / `falloff` / `shell`

| 参数 | 作用 |
|---|---|
| `radius` | 球面半径（格）。球是**空心**的，球心附近不推草 |
| `strength` | 强度，**负数 = 向内吸**（做漩涡/汇聚） |
| `falloff` | 壳体锐度：越大越只有薄薄一层壳受力（0.1 ≈ 接近实心球） |
| `shell` | 壳层厚度（相对半径）：`0.3` = 只有 ±0.3R 这一层有效，之外完全原样 |
| 上限 | 同时 8 个（设置页 `风球数量上限` 可调 0~8），重叠时力矢量相加 |

想让球动起来，就给球的关键帧（位置 / 半径）打动画 —— 半径从小变大 = 一圈往外炸开的冲击波。

---

## 兼容的光影

| 光影包 | 补丁 | 最低版本 | 已验证 |
|---|---|---|---|
| Complementary（Unbound / Reimagined） | `complementary.gw` | **r5.5+** | Unbound r5.9.3 / Reimagined r5.8.1 |
| IterationRP（公共包） | `iterationrp.gw` | **v0.8.26+** | v0.8.26 |

* **不看包名，只看包内部结构**：补丁在固定相对路径里做逐字符锚点匹配，所以光影包/压缩包**随便改名都不会匹配失败**。
* **能和别的补丁共存**：补丁只替换包里**固定几行**、另外新增两个独立文件，不重写整份 shader。实测「已经打过 IRLights 的 Complementary」10 条锚点全中；IRLights 的 IRP 补丁只动 `lang/en_us.lang`、`shaders.properties` 和各个 `_FS`，与我们改的植被文件不重叠 —— 所以两者可以叠加（**先 IRLights，再本补丁**）。
* 换了新版本也能试着打：任何一条锚点没命中，补丁器会**删掉副本**并报出是哪一句 —— 不会留下看起来正常、其实半成品的光影包。
* 只有两种包打不上：① 已经是 `*_GrassWave` 副本（请选源包）；② 包里的植被代码已被别的**同类**改动改写过（例如旧的 `GrassWaving-test` 变体），那些行已经不存在了 —— 此时它会删掉副本并告诉你是哪一行，IRP 请用**原始公共包**。

---

## 主要实现原理（by deepdeek-v4.1flash-1017）

### 1. 对光影做的三处改动

| 改什么 | 怎么改 |
|---|---|
| 新增 `WindControl.glsl` | 把 `WIND_DIR_X/Y/Z` 解成「水平单位方向 `hdir` + 强度 `\|W\|` + 水平占比」，供植被调用 |
| 替换 1 行位移 | 草的世界位移从 `原摆动` 变成 `原摆动 + 顺风倒伏 + 风球推力`（三项单位都是**格**） |
| 二格高植物上段 | 高度权重从「整段平移」改成 `0 → 1 → 2` 的直线，与 Complementary 的 `waveMult` 对齐 |

两个包的注入位置不同，落点数值刻意一致：

| | Complementary | IterationRP |
|---|---|---|
| 注入点 | `DoWave_Foliage()` 的 `wave` 向量（`wave.xz += push`） | `WavingPlants()` 的 `worldPos` |
| 倒伏量 | `WIND_LEAN_FOLIAGE(5.0) × 0.1` = **0.5 格** | `WIND_LEAN_BLOCKS` = **0.5 格** |
| 竖直 | `-\|倒伏\| × 0.10`，气流 `0.06/格` | 同左 |

`WIND_DIR_*` 能打关键帧，是因为 BBS 会把 `#define WIND_DIR_X 0.0 //[...]` 改写成真正的 uniform（选项名还必须在 `lang/*.lang` 里注册）。

### 2. 位移公式

```glsl
hdir = normalize(WIND_DIR.xz)
lean = hdir * 0.5 * |WIND_DIR| * heightWeight    // 顺风倒伏（格）
sway = offset * windStrength                     // 包自己的摆动，原样保留
push = hdir_s * amp                              // 风球推力，amp 见第 3 节

worldPos.xz += sway + lean + push
worldPos.y  += -|lean| * 0.10                    // 只补一点下沉

heightWeight：单格植物 0 → 1；二格高上段 1 → 2
```

`|WIND_DIR| = 0` 时 `lean = push = 0`，位移逐位等于原版光影。

### 3. 风球的数学

单个球（`d = 顶点 − 球心`，半径 `R`，`x = |d|/R`，`dd = x − 1`）：

```glsl
u    = |dd| / L
band = exp(-3u) * max(0, 1 - u*u)         // 球面处 1；|dd| >= L 处严格 0
infl = pow(band, falloff)                 // falloff = 壳体锐度，越大越薄
f    = (d / |d|) * strength * infl        // 多个球的 f 矢量相加

L    = clamp(spd * 0.35 / R, shell, 1.0)              // 回落带宽度（×R）
amp  = 1.6 * mag / (1.6 + mag),  mag = 0.5 * |f|      // 软膝 → 推力（格）
```

三个数各自解决一件事：

| 量 | 取值 | 解决什么 |
|---|---|---|
| `L = spd × 0.35 / R` | 波前 0.35 秒走过的距离 | 波前走完 `L×R` 格正好 0.35 秒 → **回落时间与半径、速度无关** |
| `max(0, 1-u²)` | `u ≥ 1` 处归零 | 球心与球外**严格 0** → 真·空心，草一定回得到原样 |
| `1.6·mag/(1.6+mag)` | 渐近 1.6 格 | **没有硬平台** → 强度再大也还在继续变（不是 `min`） |

`spd` = 球心速度 + 半径变化率（Java 侧帧差 + 0.15 秒 EMA），是连续量；`shell` 与 `falloff` 来自表单参数。
Java 每帧把离相机最近的 8 个球推成 65 个 uniform（`wave{i}X/Y/Z/R/S/E/T/Spd` + `waveCount`，相机相对坐标），shader 端求和。

### 4. 四条硬约束（不遵守就会坏）

| 约束 | 违反后的表现 |
|---|---|
| 只加不改，不 `mix` 覆盖包自己的摆动 | 风一过草「啪」地弹回原样 |
| 风向不进噪声采样坐标 | IRP 噪声靠 `timer × 方向` 推进（`timer` 几千秒），改风向 = 平移噪声场 → 整片草抽搐 |
| 倒伏量按「格」直接加，不乘 `windStrength` | 倒伏随阵风噪声一伸一缩，幅度也对不上 Complementary |
| 只有连续量：不用逐 tick 速度、不设阈值 | 20 Hz 阶跃 → 一顿一顿 |

---

## 构建

需要 **JDK 17**，以及本机的 BBS / Iris jar（不随仓库分发）：把 `local.properties.example` 复制成
`local.properties`，填好 `bbs_jar=` 和 `iris_jar=`（或用环境变量 `BBS_JAR` / `IRIS_JAR`）。

```bash
gradlew remapJar
```

产物在 `build/libs/grasswave-1.0.1.jar`，丢进 `mods/` 即可。

环境：**Minecraft 1.20.1 · Fabric · BBS 2.7 · Iris 1.7.6**

### 校验（`tools/`）

```bash
python tools/verify_patch.py       # 补丁锚点是否还命中（不修改任何源包）
python tools/check_both_packs.py   # 两份 .gw + Java + 已安装 jar 是否同步
python tools/annotate_shots.py     # 重新生成 docs/images 里的教学图（打红框）
```

---

## 已知限制

1. 风球数据比画面**晚 1 帧**（`RENDER_AFTER` 在本帧地面画完之后跑），60fps 下无感。
2. 同时最多 **8 个球**；这个数字在 Java、shader、两份 `.gw` 里各写一次，改要一起改。
3. 补丁作用在光影包**原有**的植被分支上（原版材质 / `mc_Entity`）；模组或资源包自定义的植物如果不走这套分支，不会被吹动。
4. `IterationRP` 默认是关着植被摆动的，补丁会**强制打开** `WAVING_PLANTS`（否则注入的代码不进编译）；`SHADOW_WAVING_PLANTS` 保持默认关闭。
5. 补丁器**不会**自动重载光影，打完之后自己去光影菜单里选一次。
6. 风球参考线（3 环 + 3 轴）跟随 GrassWave 的 `show_guides`；可选联动 **BBS Cubed** 的「IRL」可见性开关
   （`follow_irl_visibility`，默认开）。关掉它就只认 GrassWave 自己的开关；没装 Cubed 时这一项没有任何作用。

---

## 许可

[MIT](LICENSE) © 2025 GrassWave

开发过程、踩坑记录与更细的技术说明见 [`docs/DEVNOTES.md`](docs/DEVNOTES.md)。
