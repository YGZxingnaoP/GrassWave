> **内部开发笔记（不是给用户看的 README）**
>
> 这里保留了 v19→v33 的全部踩坑记录、每条补丁规则、参数推导和验证清单。
> 面向用户的说明见根目录的 [`README.md`](../README.md) / [`README.en.md`](../README.en.md)。
>
> 注：脚本已经搬到 `tools/`，下面出现的 `python verify_patch.py` 等请按
> `python tools/verify_patch.py` 理解；`wind_demo.html`、`gen_icon.py` 同理在 `tools/` 里。

# GrassWave —— BBS 风球 · 植被冲击风

BBS 插件 + 一个「风球」Form（重物落地式的径向冲击风）+ 公共光影包补丁器。

**当前版本：v40**　交付物：`mods/GrassWave-1.1.0.jar`（已安装）


### v40 这次改了什么（IRP 高草"上段越推越多、中间断开"，**要重打补丁**）

不是顶面高度的问题，是**采样点被自己的位移推着走**。IRP 的注入顺序是：

```
(1) worldPos.xz += 摆动            ← 先动了
(2) worldPos.xz += 顺风倒伏         ← 又动了（上段 heightWeight = 2，动得最多）
(3) 用 worldPos.xyz 去采样风球 / 风箱
```

也就是风箱是拿**已经被吹歪之后的坐标**判定的。上段先被推 0.5~1 格，采样点跟着漂，
在 `spread` 过渡带里 `prof` 就变了 → 上段拿到更多力 → 上段推得更远 → 中间断开。
这是个正反馈：位移 → 采样 → 更大的位移。

comp 没这个毛病：`GrassWaveApply` / `ApplyWindToWave` 传的是 `playerPos.xyz + cameraPosition.xyz`，
即**位移之前**的原始坐标。

| # | 修法 |
|---|---|
| 1 | IRP 在动 `worldPos` 之前先存一份 `vec3 gwSamplePos = worldPos.xyz;` |
| 2 | 所有**采样**都用它：风箱梳理 `GrassWaveComb`、风箱倒伏 `GrassWaveRegionLean`、风球 `GrassWavePush`、全局倒伏 `GetWindLean`、升降气流 `GetWindLift`、风箱竖直 `GrassWaveRegionLift` |
| 3 | 位移仍然照旧累加到 `worldPos` 上（顺序、量级都没变） |
| 4 | 版本 `Patcher.VERSION = 40`、两份 `.gw` `@version 40` —— **必须重打补丁** |


### v39 这次改了什么（IRP 两格高植物从中间断裂，**要重打补丁**）

v38 把风箱的竖直采样改成了"植物根部 Y"，但根部 Y 是 `floor(worldPos.y)`（上段再减 1）。接缝那一层有
**两枚重合顶点**（下段顶边 / 上段底边），`floor` 让它们算出不同的根部 Y：

```
根部 y = n：下段顶点 y = n, n+1；上段顶点 y = n+1, n+2
  下段：floor(n)=n，floor(n+1)=n+1
  上段：floor(n+1)-1=n，floor(n+2)-1=n+1
  → 接缝（y=n+1）：下段算 n+1，上段算 n —— 差 1 格 → prof 不同 → 中间裂开
```

| | 箱顶面正好卡在接缝层时的接缝两侧推力 |
|---|---|
| v38 `floor(y)` / `floor(y)-1` | 0.0000 格 vs 0.5000 格 → **差半格，裂开** |
| v39 `floor(y - 0.5)` | 0.5000 格 vs 0.5000 格 → **连续** |

修法：两份 `.gw` 都改成 `floor(y - 0.5)`，并把"上段减一格"的特判**删掉**（不再需要看 mat / mc_Entity）：

```
下段：floor(n-0.5)=n-1，floor(n+1-0.5)=n
上段：floor(n+1-0.5)=n，floor(n+2-0.5)=n+1
→ 接缝两边都是 n
```

顺带的好处：采样点整体贴近根部 0.5 格，`prof` 不再随顶点高度漂。

> 为什么 comp 看起来没事、IRP 裂：两边其实是同一个公式，只是 comp 下段只有**顶边**参与位移
> （包自带 `gl_MultiTexCoord0.t < mc_midTexCoord.t || fract(y+0.21) > 0.26` 的判定），
> 而 IRP 是每枚顶点都按 `heightWeight` 位移 —— 露馅的就成了 IRP。修完两边一致。

复刻脚本：`build/tmp/seam_check.py`（接缝一致性）、`build/tmp/region_v38_check.py`（上下段推力）。


### v38 这次改了什么（风箱对两格高植物的竖直采样，**要重打补丁**）

问题：风箱的 `prof` 是按**顶点**坐标算的，竖直方向也参与。两格高植物的上段顶点比下段高 1 格 → 拿到更小的 `prof`，再乘 1.0→2.0 的直线倍率，结果"下半身倒、上半身直立"。用 Python 复刻剖面算过：

| 箱子竖直半长 | 草顶（离箱心 1.8）在 spread=0 时 |
|---|---|
| 3.0（默认 scale 1） | 0.5 格（正常，整株一致） |
| 1.5（Y 压到 0.5） | **0.010 格**（只有正常值的 2%） |
| 1.0（Y 压到 0.34） | **0.000 格**（上段完全不动） |

spread 只是把这段梯度拉宽（spread=2 时上段从 1% 抬到 28%），负 spread 直接归零 —— 治不了根。

| # | 修法 | 关键点 |
|---|---|---|
| 1 | 风箱采样点改成**植物根部**的 Y | 整株一个推力 → 上段是干净的一次线性倒伏，和全局风同观感（全局风的倒伏量与高度无关，只由 `waveMult` 那条直线管高度） |
| 2 | 根部 Y 怎么拿 | comp：`DoWave()` 里按 mat 算 —— 上段 `mat == 10021`（独立的"上层植被"方块）要**往下退一格**，其余用 `floor(worldPos.y)`；IRP：注入点本来就知道 `mc_Entity.x`（7020 下段 / 7021 上段） |
| 3 | 为什么不用"顶点所在方块的中心" | 试过：接缝处下段顶边与上段底边是**两枚重合顶点**，各自取自己方块的中心 → `prof` 不同 → 草从中间裂开。必须整株用同一个 Y |
| 4 | 为什么走文件级变量 | `.gw` 里 `playerPos.xyz += wave * waveMult;` 那个 swap 会**同时命中** `DoWave_Foliage` 与 `DoWave_Leaves`（两行一模一样），只给一个加参数会编译不过 → 在 `grasswave.glsl` 顶部声明 `float gwPlantBaseY;`，`DoWave()` 写、`GrassWaveApply` 读 |
| 5 | 没变的 | 水平方向仍然逐顶点采样（箱子的水平边界一点没变）；风球仍然逐顶点（球面梯度就是它的形状）；盒内 `prof` 恒为 1 —— **没有任何内部衰减** |
| 6 | 版本 | `Patcher.VERSION = 38`、两份 `.gw` `@version 38` —— **必须重打补丁** |

复刻脚本留在 `build/tmp/region_twoblock.py`（逐顶点 vs 整格对比）、`build/tmp/region_v38_check.py`。


### v37 这次改了什么（风箱的拉伸逻辑与全局风对齐，**要重打补丁**）

起因：默认参数下风箱的「拉伸」一眼就看得出和全局风不是一路。查完代码，是三处实现差异（不是观感问题）：

| # | 问题 | 修法 |
|---|---|---|
| 1 | **力度口径不同**：全局 `5.0 × 0.1` = 0.5 格/单位强度且无上限；风箱走软膝 `1.6m/(1.6+m)`，dir=1 只有 0.381 格，封顶 1.6 格 | 风箱改成线性 `GW_REGION_LEAN = 0.50`（格 / 每单位 `\|dir\|`），和全局同一个口径、**不走软膝**。风球保持 v33 那套软膝 —— 球的手感一行没动 |
| 2 | **球和箱会互相抵消**：`f = 球 + 箱` 求和后再按合力归一化，方向相反时两股力一起归零；而且 `hl = (regionCount<0.5) ? length(f.xz) : length(f)` 让「场景里多了一个风箱」把已有风球的力度改掉 | 球、箱各自算推力再相加（`pushSp` / 风箱梳理两路）。`hl` 恒取 `length(fSp.xz)`，那条 `regionCount` 分支删除 |
| 3 | **方向逻辑不同**：全局 `ApplyWindToWave` 是"重建"（沿顺风投影 + 倒伏，侧向压到 0.35），风箱只是往 `wave` 上加一个常向量 → 盒内草"歪着还在自己乱摆" | 风箱也走同一套梳理式：`combed = D*(along + GW_REGION_LEAN*hRg) + P*(cross*WIND_CROSS_SCALE)`，用 `profSum`（覆盖率）加权。沿 `dir` 的投影**原样保留** → 振荡不丢、推力消失不会「啪」地弹回 |

**明确不做的**：盒内 `prof` 恒为 1 → 满力，**任何内部衰减都被禁止**（填充模式就是"整块地满风"）。盒外 `profSum = 0` → 一个字节都不动，`regionCount = 0` 时仍与 v33 逐位一致。

顺着改的连带项：

| 项 | 内容 |
|---|---|
| `profSum` | `GrassWaveRegionAdd` 多一个 `inout float profSum`，`GrassWaveRegionAccum` 多一个 `out float profSum`（两份 `.gw` 同步）——只用于风箱梳理的权重，不参与 `fadd` |
| IRP 三个新函数 | `GrassWaveRegionLean`（0.5 × dir.xz）、`GrassWaveRegionLift`（0.5 × dir.y）、`GrassWaveComb`（盒内梳理）。`GrassWavePush` 只剩风球 |
| IRP 施加顺序 | 梳理放在**全局 `FoldOffsetToWind` 之后**（和 comp 一致：全局先混、盒内由风箱说了算）。顺手补了风箱的水平下沉 `-length(regionLean) * WIND_DIP`，以前 IRP 里漏了这条 |
| IRP 竖直口径 | 以前 `regionF.y`（= dir.y 原值，1 格/单位）直接加，comp 是 0.381 格/单位 → 现在两边统一为 `0.5 × dir.y` |
| 版本 | `Patcher.VERSION = 37`、两份 `.gw` `@version 37` —— **必须重打补丁** |
| 校验器 | `check_both_packs.py` 里那批 v34 的断言同步改成 v37 的（球/箱分离、梳理式、profSum 贯通、IRP 顺序） |


### v34 这次改了什么（风箱 + 代码整理）

新增 Form「风箱」（`WindRegionForm`）：框一块方盒 / 椭球，风箱内按 `(x,y,z)` 吹风。上限 4 个，与 8 个风球并存。
**风球一行没改**（`GrassWaveOne` / `wave{i}*` 65 个 uniform / 风球行为全部原样）。

| # | 内容 | 关键点 |
|---|---|---|
| 1 | `GuideGlState` | 参考线的 GL 状态机收成一份（framebuffer draw/read、viewport、shader、shaderColor、depthTest、depthMask、cull、blend、blendFuncSeparate）。全项目 `GL11.glGet*` 只允许出现在这里 |
| 2 | `RegionRegistry` | 照 `WaveRegistry`：`beginFrame/submit/endFrame/getRG*`、IdentityHashMap、最近 4 个、endFrame 里相机相减、空槽位 `HX=HY=HZ=0` |
| 3 | 53 个 uniform | 每风箱 13 个（`X/Y/Z/HX/HY/HZ/DX/DY/DZ/E/T/S/M`）× 4 + `regionCount`。名字在 Java 与两份 `.gw` 里逐字一致，改要一起改 |
| 4 | 风箱 shader | `GrassWaveRegionAdd`（单风箱剖面）/ `GrassWaveRegionAccum`（4 区累加 + takeOver）/ `GrassWaveRegionForce` / `GrassWaveWind` |
| 5 | 全局风向带 pos | Complementary：`GetWindRaw/GetWindRawAt/GetWindVectorAt/ApplyWindToWave(wave, lean, pos)`；IRP：`FoldOffsetToWind/GetWindLean/GetWindSwayDir/GetWindLift` 全部加 `pos` |
| 6 | 线框 | 方状 12 条棱 + 3 轴、球状 3 个**椭球**环 + 3 轴、一根风向箭头（长 `3 格`，指向真实风向）。一律走 `WindSphereGuideRenderer.axis()`，**禁用 `Draw.fillBoxTo`**（Z 镜像） |
| 7 | 版本 | `Patcher.VERSION = 35`、两份 `.gw` `@version 35`、模组 `1.1.0` —— **用户必须重打补丁** |

**实测反馈后的四处修正（v1.1.0 定稿前）**

| # | 问题 | 修法 |
|---|---|---|
| 1 | 风箱面板里另有一套「半长 X/Y/Z」，和 Form 自己的「变换 → 缩放」重复 | 面板里的三个半长**删掉**；`WindRegionForm.BASE_HALF = 3.0` 作基准，collector 推给 shader 的半长 = `3 × |scale|`，线框直接画基准半长（栈里自带 scale）。所以 scale 1 = 6 格见方，拉缩放就是拉箱子 |
| 2 | `replace` 开关一开，草受到的力差一个量级 | 替换风箱原来只走「接管风向量」这条路、推力被丢掉（`fall` 只在有叠加风箱压住时才加回 `fadd`）。现在**推力不分模式**：所有风箱都 `fadd += dv * prof`，`replace` 只决定「要不要接管这块箱子里的全局风向」。`fall` 变量随之删除 |
| 3 | 风箱默认 `dirX = 1` —— 一放下来就自己吹 +X | 三个分量默认全 `0.0`（长度 = 强度，0 = 关） |
| 4 | 风向箭头指着反方向 | BBS form 模型空间的 **X 与 Z 都与世界相反**（= 绕 Y 轴转了 180°；`Draw.fillBoxTo` 的 Z 镜像坑是同一件事）。方盒/椭球对称看不出来，箭头是唯一有方向的几何 → `WindRegionGuideRenderer` 里 `MODEL_X = MODEL_Z = -1`。**实测教训：只翻一个轴会剩另一个反着**（翻了 Z 说 X 反、翻了 X 说 Z 反 —— 说明两个都反） |
| 6 | 开关 `局部替换` 前后倾斜程度不一样 | 根因是**两条路的幅度限制不一样**：推力走 `GrassWaveApply` 的软膝 `1.6m/(1.6+m)`（受限），接管风向走 `mix(raw, D·0.76, takeOver)`（不受限）。现在改成 **替换只换方向、不改力度**：`mix(raw, (vrep/\|vrep\|)·\|raw\|, takeOver)` —— 长度原样保留，开关前后倾斜量完全一致，只改箱内顺风方向；全局风为 0 时没有长度可保留 → 什么也不发生（此时箱子仍靠推力工作） |
| 7 | **风箱 / 风球的作用区域整体镜像**（线框对、受力在反方向） | 根因：MC 的 `EntityRenderDispatcher` 在实体位移之后乘了 `rotateY(180 - yaw)`，BBS 的 `MatrixStackUtils.applyTransform` 再把 form 的 translate/rotate/scale 叠进**那个局部空间**。而 `FilmWindCollector` 直接把 `transform.translate` 当世界偏移加在实体坐标上 → 方向必反（yaw = 0 时 X、Z 恰好镜像，就是箭头要翻 X/Z 的同一个原因；风球也一起错）。修法：见 §9 —— 猜 `Ry(180-yaw)` 也不对，最终改成反解视图矩阵 |
| 8 | 想让箱子跟着 form 旋转 | `.gw` 每箱多 4 个 uniform（`rg{i}QX/QY/QZ/QW`，每箱 17 个、共 69 个），`GrassWaveRegionAdd` 进函数先做 `q = conj(rot)·(p-c) / h`，剖面全部在箱子自己的坐标系里算。箭头不再依赖任何"翻轴常量" |
| 9 | ★ **作用区域与线框/实体整体错位（XZ 镜像）** | 最终结论（读 1.20.1 字节码确认）：`GameRenderer.renderWorld` 先把**视图矩阵**塞进栈 —— `multiply(Rx(camera.pitch))`、`multiply(Ry(camera.yaw + 180))`；`EntityRenderDispatcher.render` 再 `translate(x - camX, …)`（相机相对）。所以 form 看到的 `M = V × T(相机相对) × 实体旋转 × form`。**既不能把 M 当世界坐标（风球风箱全废），也不能自己猜 actor 旋转（MC 不在这里乘 `Ry(180-yaw)`，X/Z 一直镜像）**。唯一正确解：`E = V⁻¹ × M` —— 平移列 → 原点、三轴列长 → 缩放、归一化 3×3 → 旋转。落地为 `client/wave/FormWorldCache`：两个渲染器在 `render3D` 里（**与参考线开关无关**）把结果写进去，collector 每帧读；出屏超过 500ms 才回落到实体位置 |

> 注：中途曾把风箱的「软边 / shell」删掉，用户实机确认**需要它**，已加回（`WindRegionForm.shell` → `rg{i}T`）。

**定稿前的清理与补全**

| 项 | 处理 |
|---|---|
| 死代码 | 删除 `FormOriginCache`（矩阵当世界坐标，错）、`FormSpace`（猜 `Ry(180-yaw)`，错）、`MODEL_X / MODEL_Z` 翻轴常量、`WindRegionForm.SHELL` 常量；`film collector` 里随之去掉没用到的 import |
| 风球半径与缩放 | 线框画在 form 的栈里会随「变换 → 缩放」变大，之前受力半径没乘缩放 → 现在半径也乘三个轴列长的平均值 |
| 注释里的旧结论 | 「v1 不支持旋转」全部改掉（风箱现在跟 form 一起转） |
| README | 换成用户新截图（源图放 `docs/art/tuition/5..8*-源.png`，`tools/annotate_shots.py` 打红框 + ①②③ 后输出 `docs/images/03-sphere / 04-region / 05-region-rotated / 06-morph.webp`），参数说明改成直接说数值范围与效果，不用比喻；新增 `tools/check_readme_images.py` 检查 README 引用是否有缺失 / 孤儿图 |


**两个实现细节偏离了 design 文字，但有据可依（都以 §1/§2 的"效果表"为准）**

| 位置 | design 文字 | 实际实现 | 为什么 |
|---|---|---|---|
| 填充模式 | `dd = min(dd, 0.0)` 后再算 → "内部 prof = 1" | `dd = (fill) ? max(ddRaw, 0.0) : ddRaw` | 钳到负数时内部 `u = |dd|/W` 会涨到 >1、`band` 归零，整块只剩边界一圈（那是"壳"）；钳到 0 才得到"内部满风" |
| `maskIn` | 用同一个 `dd` | 用**未钳**的 `ddRaw` | `spread = -HX` 要表现"中心最强、边界 0"就必须看得见内部深度；钳过之后 `-dd` 恒为 0，负 spread 全线失效 |
| `regionCount = 0` | 一律"逐位一致" | `hl = (regionCount < 0.5) ? length(f.xz) : length(f)`，`push.y` 也按同一条件给 | design §3/§9 要求 `GrassWaveApply` 改 3D（风箱的 D 的 y 分量要能抬起草尖），而 3D 会顺带改变**风球**的竖直推力。用这两个条件句，`regionCount = 0` 时退回 v33 的纯水平推力，逐位一致 |


### v33 这次改了什么（先看这里）

| # | 问题 | 修法 |
|---|---|---|
| 1 | 设置页的补丁按钮太多（每个光影包一个按钮） | 改成 **两个列表**（源包 / 补丁）+ 一个 **「一键补丁」** 按钮，抄 irlite 的 `UILabelList` 方案，见 `UIPatcherSection` |
| 2 | 看不出补丁支持到哪个版本 | `.gw` 头部加 `@minpack` / `@tested`，列表里直接显示「Complementary（最低 r5.5+）」 |
| 3 | 设置页内容冗杂 | 只留 `显示线框球` / `参考线跟随 Cubed 的 IRL 开关`(v1.0.1) / `风球数量上限` 三个开关；源包/补丁/结果搬进补丁面板（存 `config/grasswave/patcher.txt`） |
| 4 | 风球在**伪装 / 表单列表**里没有图标 | 两个原因：① `FormCellRenderer` 走的是 `renderPreview() → FormRenderer.renderInUI()`（**不是** `getIcon()`），而我们的 `renderInUI` 写的是"缩略图留空"→ 格子永远空白；② `Icon` 的 5 参数构造器把 `textureW/H` 默认成 256 → UV 只取到 16×16 贴图的**左上 1 像素（alpha=0）**。现在 `renderInUI` 把图标居中画进格子（上限 40px），构造器传满 8 个参数 |
| 5 | **IRP 全局风向抽搐、拉伸和 comp 差很多**（风球正常） | 见 §3.1b：① 风向不再参与噪声采样坐标 ② 倒伏量按「格」直接加、不乘 `windStrength` ③ 删掉 `cos(|倒伏|*2)` 那个把草压矮半格的竖直项 |

### v1.0.1 改了什么（**纯 Java 侧，`.gw` 与 `Patcher.VERSION` 都没动 → 不需要重打补丁**）

| # | 问题 | 修法 |
|---|---|---|
| 1 | 参考线太细（照抄 irlite 的 `clamp(r*0.0025, 0.002, 0.009)`） | irlite 的灯半径只有 0.5~2，风球默认 3、常用 1~10。改成 `clamp(r*0.0055, 0.008, 0.05)`（约 2 倍粗，5 格距离上从 1.1px → 2.5px） |
| 2 | **Iris 开着世界着色器时参考线完全看不见** | 加 `WindSphereGuideOverlay` + `GameRendererGuideMixin`：`renderWorld` 之前排队、`render()` 里 renderWorld 返回后重新绑主 framebuffer 再画（照 irlite 的 `WorldLightGuideOverlay`） |
| 3 | **球参考线有一根轴戳到球外面、球里却没有 Z 轴** | `Draw.fillBoxTo` 的 `Angle.angle` yaw/pitch 约定会把方向的 **Z 分量镜像**（实际方向是 `(x,y,−z)/len`）→ 自己发顶点画方管（`WindSphereGuideRenderer.axis()`）。详见 `docs/DESIGN-windbox.md` §13.4 |
| 4 | 设置项 `follow_irl_visibility` 显示成裸键名；风球面板缺「壳层厚度」 | 补 l10n 键（`<config>.config.<category>.<valueId>`）＋ 面板补一行 trackpad（`form.shell` 一直都在、一直进 shader，只是没入口） |

**风球图标为什么以前是空的（两处都要改，只改一处没用）**

| 位置 | 走哪条路 | v33 之前 |
|---|---|---|
| 伪装 / 表单列表的**格子** | `FormCellRenderer.render()` → `FormUtilsClient.renderPreview()` → `FormRenderer.renderInUI()` | `WindSphereFormRenderer.renderInUI()` 是空实现（"缩略图留空"）→ **格子空白** |
| 列表**状态栏**、右键菜单等 | `Form.getIcon()` → `Batcher2D.icon()` → `u = x/textureW, v = y/textureH` | `new Icon(tex, "wind_sphere", 0, 0, 16, 16)` 让 `textureW/H = 256` → UV 只覆盖 16×16 贴图的左上 1 像素（alpha=0）→ **看不见** |

现在 `renderInUI()` 用 `Batcher2D.texturedBox(texture, tint, x, y, size, size, u1, v1, u2, v2, 16, 16)`
把球居中画进格子（尺寸 = min(格宽,格高) − 6，上限 40px），`ICON` 也用 8 参数构造器。



---

## 快速开始

| 我要… | 怎么做 |
|---|---|
| 在 BBS 里放一个风球 | 添加 Form → 「风球」→ 调 `radius / strength / falloff / shell` |
| 把补丁打进光影包 | 游戏内设置页 → `风球（GrassWave）` → 在**源包列表**里点包 → 在**补丁列表**里点补丁 → 「一键补丁」→ 光影里重载 |
| 从源码编译 | 先填 `local.properties`（见 §6.1）→ `gradle remapJar` → 产物在 `build/libs/` |
| 检查补丁完整性 | `python verify_patch.py`（应 10/10/10/12 ok，0 miss） |
| 检查两份包是否同步 | `python check_both_packs.py`（应 132 项全过，含已安装的 jar） |
| 补丁打完能不能过编译（离线静态） | `python tools/check_shaders_static.py`（展开 `#include` 后检查"先定义后调用"、括号配平、Complementary 不要用 `saturate`） |
| 看效果示意 | 打开 `wind_demo.html`（浏览器直接打开，无依赖）——对比「指数回落 vs smoothstep 钉住峰值」 |
| 看**风箱（风箱定向风）**的设计 | `docs/DESIGN-windbox.md`（含两份补丁的精确锚点、uniform 契约、参考代码索引、踩坑记录） |
| 要把风箱**开工** | 把 `docs/PROMPT-windbox.md` 整段粘给执行者（自带硬约束、M0~M5 清单、验收 20 条、构建自检） |

> 两个检查脚本路径都相对脚本自身解析，**在项目根目录或在 grasswave 里跑都可以**。

**仓库里有什么 / 没有什么**

| 有 | 没有（自己准备） |
|---|---|
| `src/`（Java 源码 + 两份 `.gw` 补丁 + 图标） | `local.properties`（本机 jar 路径，含绝对路径） |
| 构建脚本、`README.md`、`wind_demo.html` | `build/` `.gradle/`（构建产物，约 56 MB） |
| 三个校验脚本 | BBS / Iris 的 jar（不分发） |
| | 光影包本身（`shaderpacks/`，属第三方，请自行下载） |

**目录体积**：源码 + 脚本只有 0.1 MB；`.gradle/` + `build/` 占 56.6 MB，全是可再生成的构建缓存，
要腾空间可以直接删（`mods\GrassWave-1.1.0.jar` 已经装好，删了不影响游戏，只是下次编译要重下依赖）。

进游戏后按 **§7 的顺序**验证，不要凭感觉。

---

## 0. 上一版为什么"完全没效果"（有日志，不是猜）

`logs/latest.log`：

| 时间 | 事件 |
|---|---|
| 19:34:01 | `Using shaderpack: ..._IRLights`（**不含** grasswave 的包，先建了 pipeline） |
| 19:34:01 | `[GrassWave] injected shader uniforms` ← **全程只出现 1 次** |
| 19:34:07 | `Using shaderpack: ..._IRLights_GrassWave`（真正要用的包，新建 pipeline） |

旧 `CustomUniformsBuilderMixin` 里有个 `private static boolean grasswave$injected`，注入一次就永久置真。
而 Iris **每换一次光影都会新建 `CustomUniforms`**，于是 uniform 全注到了那条没用的 pipeline 上，
真正在用的 pipeline 里 `waveCount` 恒为 0 → shader 恒走"球外"分支 → 草一动不动。

修法：去掉 static 开关，每次 `build(holder)` 都注入（每个 build 产出不同对象，不会重复）。
日志里现在应该每次 reload 都能看到一行 `injected shader uniforms`。

---

## 1. 结构

```
grasswave/                                  ← 仓库根（Fabric 1.20.1 + bbs 2.7）
├─ README.md                                ← 本文档
├─ .gitignore / .gitattributes              ← 只提交源码；.gw 强制 LF
├─ local.properties.example                 ← 复制成 local.properties 填本地 jar 路径
├─ build.gradle / settings.gradle / gradle.properties
├─ wind_demo.html                           ← 回落曲线可视化对照（浏览器打开）
├─ verify_patch.py                          ← 离线校验 .gw 锚点（不改源包，含 @version 检查）
├─ check_both_packs.py                      ← 回归检查：两份包 + Java + jar 是否都同步
├─ to_lf.py                                 ← 把 .gw 统一成 LF（可选，跑一次即可）
├─ gen_icon.py                              ← 重新生成 assets 里的 16×16 风球图标
└─ src/main/
   ├─ java/com/grasswave/
   │  ├─ GrassWaveClient.java               client 入口：图标资源包 + Form/渲染器注册
   │  ├─ GrassWaveAddon.java                bbs-addon 入口：设置页 "grasswave"
   │  ├─ GrassWaveClientAddon.java          bbs-client-addon 入口：L10n / 分类 / 编辑器 / 每帧收集
   │  ├─ form/WindSphereForm.java           radius / strength / falloff / shell
   │  ├─ wave/WaveRegistry.java             每帧重建的球数据（相机相对 float）
   │  ├─ client/GrassWaveSettings.java      设置项静态引用（show_guides / follow_irl_visibility / max_spheres）
   │  ├─ client/wave/FilmWindCollector.java 从 film 的 actor 实体取球心
   │  ├─ client/compat/CubedCompat.java     反射读 BBS Cubed 的 isIrlVisible()（缺类/异常 → true）
   │  ├─ client/render/WindSphereFormRenderer.java  可见性判定 + 图标 + 转交参考线
   │  ├─ client/render/WindSphereGuideRenderer.java 参考线几何（48 段环带 + fillBoxTo 方管）
   │  ├─ client/render/WindSphereGuideOverlay.java  Iris 开启时延后到 renderWorld 之后回放
   │  ├─ client/ui/UIWindSphereForm.java            form 编辑页
   │  ├─ client/ui/UIWindSphereFormPanel.java       半径/强度/壳体锐度
   │  ├─ client/ui/WindSphereFormSection.java       表单列表里的「风球」分类
   │  ├─ client/ui/UIPatcherSection.java            设置页的补丁面板（两个列表，v33）
   │  ├─ client/patch/Patcher.java                  .gw 解析 / 复制包 / 校验
   │  ├─ client/patch/PatchSelection.java           选中的包/补丁（config/grasswave/patcher.txt）
   │  └─ mixin/
   │     ├─ CustomUniformsBuilderMixin.java  往 CustomUniforms 里塞 65 个 uniform
   │     ├─ GameRendererGuideMixin.java      参考线的帧边界（beginFrame / flush），抄 irlite
   │     └─ UISettingsOverlayPanelMixin.java 把 UIPatcherSection 挂进设置页
   └─ resources/assets/grasswave/
      ├─ textures/icons/wind_sphere.png
      └─ patches/{complementary.gw, iterationrp.gw}
```

**只剩 3 个 mixin**，因为这三件事官方 API 覆盖不到（IRLights 也只能这么做）：

| mixin | 为什么必须 |
|---|---|
| `CustomUniformsBuilderMixin` | 往 Iris 自定义 uniform 里塞值，BBS 自己也是这么干的 |
| `UISettingsOverlayPanelMixin` | 设置页里插自定义 UI（按钮/列表），无 API |
| `GameRendererGuideMixin` | Iris 世界里参考线必须在 `renderWorld` **之后**画，BBS/IRL 都没有"帧末尾"事件（`require = 0`，注不上就退化成立刻画） |

其余全部走 BBS 官方事件（`bbs-client-addon` 入口，`@Subscribe`）：
`RegisterL10nEvent` / `RegisterFormSectionsEvent` / `RegisterFormEditorsEvent` / `FilmEvents.RENDER_AFTER`。

---

## 2. 数据链路

```
每帧 FilmEvents.RENDER_AFTER(BaseFilmController, WorldRenderContext)
   │  controller.getEntities()  →  每个 actor 实体（镜头外也在）
   │  entity.getForm() instanceof WindSphereForm ?
   │  球心 = lerp(prev, cur, tickDelta) + form.transform.translate
   │  波前速度 = |球心速度| + |半径变化率|，按帧差算完再过 0.15s EMA（连续量，没有 tick 阶跃）
   ▼
WaveRegistry.beginFrame(相机) → submit(entity, x,y,z, r,s,e,shell, spd) → endFrame(上限)
   │  以实体实例为键（IdentityHashMap，不会撞）
   │  排序取最近 N 个；发布成**相机相对** float
   ▼
CustomUniformsBuilderMixin → wave{i}X/Y/Z/R/S/E/T/Spd (i=1..8) + waveCount（共 65 个）
   ▼
光影 shader 里的 GrassWaveApply / GrassWaveIRP
```

**为什么不挂 `FormUtilsClient.render`**：那条路只在球被画出来时才触发（镜头外就丢），
而且 UI 预览里的矩阵是垃圾，会把球心写坏 —— 旧日志里 `count=1` 但球心在
`(-9,-64,10)` / `(11,-58,36)` 之间乱跳就是这个原因。

---

## 3. 效果模型（物理：重物落地）

### 3.1 全局风向（test 的 windControl，**必须保留**）

补丁会把 test 包的全局风向系统原样搬进公共包（两个包各一套，名字/路径按各自的约定）：

| | Complementary | IterationRP |
|---|---|---|
| 实现文件 | `shaders/lib/misc/windControl.glsl` | `shaders/Lib/IndividualFunctions/WindControl.glsl` |
| 选项位置 | `shaders/lib/common.glsl` | `shaders/Lib/Settings.glsl`（Plants 区块） |
| 手感常数 | `WIND_CROSS_SCALE 0.35 / WIND_DIP 0.10 / WIND_LEAN_FOLIAGE 5.0 / WIND_LEAN_LEAVES 4.0 / WIND_LIFT_SCALE 0.6 / WIND_LIFT_MAX 8.0` | `WIND_CROSS_SCALE 0.35 / WIND_LEAN_BLOCKS 0.50 / WIND_DIP 0.10 / WIND_LIFT_SCALE 0.06 / WIND_LIFT_MAX 0.8` |
| 入口 | `ApplyWindToWave(wave, lean)` | `FoldOffsetToWind` + `GetWindLean` + `GetWindSwayDir` + `GetWindLift` |

两个包都加 `WIND_DIR_X / WIND_DIR_Y / WIND_DIR_Z` 三个 BBS 光影曲线选项（默认 0.0，-10.0~10.0 步长 0.1）。
三个都是 0.0 时全部走"原版分支"，与原版逐位一致。

**⚠ 关键：选项要被 BBS 曲线识别，必须同时有**

1. `#define WIND_DIR_X 0.0 //[...]`（值 + 取值列表）
2. `lang/<...>.lang` 里的 `option.WIND_DIR_X=...` ← **这一条才是"注册"**

依据：`BBSRendering.getShadersSliderOptions()` = `getSliderProperties()` ∪ `getShadersLanguageMap()`，
而 Complementary 自己的选项（`WAVING_I` 等）**根本不在 `shaders.properties` 里**，只有 lang 条目——
所以 `option.NAME=` 就是注册，`shaders.properties` 的 `sliders=` / `screen.*` 只是 Iris GUI 摆位。

v14 之前漏了 lang 条目 → 选项没注册 → 曲线调它只是改了个没人读的 `#define`（用户报的"曲线不生效"）。
v16 起：
- Complementary 只有 `lang/en_US.lang` → 写它一条就够；
- IRP 同时有 `lang/en_us.lang` 和 `lang/zh_cn.lang` → **两个都要写**（中文客户端会读 zh_cn，
  只写 en_us 的话中文环境照样不生效）。
**不要**去改 `sliders=`/`screen.*`：Unbound 与 Reimagined 的 properties 结构不同，加了会让 Reimagined 打不上补丁。

### 3.1b IRP 的「抽搐 + 拉伸差很多」（v33 修的，**别再改回去**）

IRP 的草分支长这样（`Lib/IndividualFunctions/WavingPlants.glsl`）：

```glsl
vec2 uv = (worldPos.xz + timer * vec2(5.0, -1.0)) * 0.05;
float windStrength = BicubicBlurTexture(uv) * 0.85 + 0.15;   // ← 噪声，每帧都在滚
windStrength *= lightWeight * lightWeight;                   // ← 光照
windStrength *= grassWeight * GRASS_AMPLITUDE;               // ← 高度 + 设置
...
worldPos.xz += (offset + lean) * windStrength;
worldPos.y  += (cos(max(abs(x)*2.0, abs(y))) - 1.0) * windStrength;
```

**v32 及以前**把风向的三件事都接进了上式，一共踩了三个坑：

| 坑 | 写法 | 症状 |
|---|---|---|
| A | `vec2 gustDir = mix(vec2(5,-1), 风向*WIND_GUST_LENGTH, blend); vec2 uv = (worldPos.xz + timer*gustDir)*0.05;` | 风向一变，噪声场就以 **timer 倍**（几千秒量级）平移 → 整片草的噪声图案"抽"过去 |
| B | 倒伏量 `lean` 塞进 `(offset + lean)`，一起乘 `windStrength` | 倒伏量随 gust 噪声在 **0.15~1.0 倍**之间起伏（一伸一缩），还跟着光照 / `GRASS_AMPLITUDE` 漂 → 幅度永远对不上 comp 的 0.5 格 |
| C | `worldPos.y += (cos(max(\|lean.x\|*2, \|lean.y\|)) - 1.0) * windStrength` | 倒伏 0.5 格时 `\|lean.x\|*2 ≈ 1.5` → `cos(1.5)-1 ≈ -0.93` → **把草压矮半格**，而且随摆动来回变 = 又矮又抽 |

**v33 的三条修法（对应上面三个坑）**：

```glsl
// A：噪声采样方向永远用原版固定向量，风向只影响"往哪边倒"
vec2 uv = (worldPos.xz + timer * vec2(5.0, -1.0)) * 0.05;      // 一个字符都别改

// B：摆动照旧乘 windStrength；倒伏按"格"直接加
worldPos.xz += FoldOffsetToWind(offset) * windStrength;
vec2 windLean = GetWindLean(vec2(-0.05, 0.02) * rainAmp.x * windStrength, heightWeight, windFade);
worldPos.xz += windLean;                                        // 0.5 格 / 单位长度，稳定

// C：竖直只保留"跟摆动有关"的原版下沉 + 一点点倒伏下沉
worldPos.y += (cos(max(abs(offset.x) * 2.0, abs(offset.y))) - 1.0) * windStrength;
worldPos.y += -length(windLean) * WIND_DIP;                     // 0.05 格，和 comp 同量纲
```

为什么这样就和 comp 一致：Complementary 的曲线是
`wave = ApplyWindToWave(wave, 5.0)` → `wave *= 0.1`，也就是**沿风向加一个恒定的 0.5 格**，
噪声只调制往复摆动、不调制倒伏，而且 comp 的噪声相位只跟 `frameTimeCounter` 和位置有关
（`GetRawWave(pos, wind)`），压根没有"方向 → 采样坐标"这条通路。
IRP 现在也是这个结构，所以同一段曲线动画在两个包里看起来是一条线。

`GetWindLean(fallback, heightWeight, fade)` 的 `fade` 是 `WAVING_RANGE` 的视距淡出
（默认 64 格，48→64 之间从 1 淡到 0）。倒伏和风球推力都乘它，否则会看到
"远处只有倒伏、没有摆动"的草。

**WIND_DIR_* 全 0 时仍与原包逐位一致**：`FoldOffsetToWind` / `GetWindLean` 在无风时原样返回
传入值，而传入值就是原版那两项，`grassWeight` 的 0.6 / 1.2 数字也**原封不动**保留。


### 3.2 二格高植被的上段拉伸（test 的 FOLIAGE_UPPER_STRETCH）

公共包里 `mat == 10021`（Upper Layer Foliage）原本是 `DoWave_Foliage(..., 1.0)` —— 整段刚性平移，
所以二格高的草/花只会平移、不会弯。补丁改成 test 的写法：

```glsl
DoWave_Foliage(playerPos.xyz, worldPos, 1.0 + step(gl_MultiTexCoord0.t, mc_midTexCoord.t) * FOLIAGE_UPPER_STRETCH);
```

`#define FOLIAGE_UPPER_STRETCH 1.0`。

**为什么必须是 1.0**：位移沿高度的倍率要是严格线性的。
下段 = 底 0 → 顶 1.0；上段 = 底 1.0 → 顶 1.0 + S。
- `S = 1.0` → 0 / 1.0 / 2.0，**等比递增 = 一条直线地倒**；
- `S = 0.6`（test 原值）→ 0 / 1.0 / 1.6，接缝处斜率从 1.0 掉到 0.6，会留下一个折角，
  看起来就是"两段各弯各的"（用户报的割裂感）。

中线判定用的是 `step(v, mid)`，不依赖 UV 具体数值范围，所以在图集/局部空间下都能拿到有效梯度。

IRP 那边没有 `waveMult`，用的是一个**单独算的** `heightWeight`（v33 起），
它和 Complementary 的 `waveMult` 是同一条直线：单格植物 `0 → 1`，二格高上段 `1 → 2`。

```glsl
float heightWeight = step(gl_MultiTexCoord0.y, mc_midTexCoord.y);   // 单格：下 0 / 上 1
if (mc_Entity.x == 7021.0){                                        // 上段：中线的顶点是底端
    heightWeight = 1.0 + (1.0 - step(mc_midTexCoord.y - 1e-4, gl_MultiTexCoord0.y));
}
```

为什么不能像 v32 那样写成 `max(grassWeight, 1.0 - gl_MultiTexCoord0.y)`：

* `gl_MultiTexCoord0.y` 是**图集**坐标，不是 0~1 的贴图内坐标，`1.0 - v` 的量级取决于这张图在
  图集里的位置（可能 0.23、也可能 0.78），拼出来的权重是随机的；
* 二格高上段的两个顶点都在贴图上半，`step(v, mid)` 两边都是 1 → 分不开。
  只能靠"中线那个顶点"来区分：它正好落在 `mc_midTexCoord` 上（留 1e-4 容差），是**底端**。

**原包的 `grassWeight`（7020 = 0.6，7021 = 0.6/1.2）保持原样不动**，它继续只用于摆动；
倒伏和风球推力用 `heightWeight`。这样 `WIND_DIR_*` 全 0 时摆动仍与原包逐位一致。


### 3.3 风球（叠加在全局风向之上）

球是**空心**的，只有贴着球面的一薄层壳干涉植被，方向 = 从球心指向该顶点。

```
x = 距离 / 半径        shell = 壳层厚度（每个球自己的 wave{i}T，表单里的 shell 参数，默认 0.30）
| x - 1 | >= shell  → 强度 0        （球心方向和外侧都完全原样）
| x - 1 | = 0       → 强度 1        （球面最强）
band = 1 - smoothstep(0, shell, |x-1|)
强度 = pow(band, falloff)
```

`falloff` 是**壳内锐度**（越大越只有紧贴球面的一层受力）；
`shell` 是**壳层厚度**（0.30 = 只有 ±0.3R，离球面 0.3R 以外严格为 0 = 掠过即恢复原样）。
v23 起 `shell` 从 `#define GW_SHELL` 变成**可配置**：`WindSphereForm.shell` →
`WaveRegistry` → uniform `wave{i}T` → `GrassWaveOne(..., t)`，`t<=0` 时退回 `GW_SHELL`。

### 3.4 风球的叠加方式（v25 起：**只加不改**）

```glsl
// v24 及以前（错误）：把包自己的摆动"赋值"掉
wave.xz = mix(wave.xz, 径向方向, blend);   // ← 球内草的往复摆动被抹掉，离开时 blend→0 就"啪"地弹回

// v25（正确）：只在原摆动上叠加推力
wave.xz += (h / hl) * (lean * (1.0 - exp(-hl)));
```

**为什么必须是"加"**：`wave` 是光影包自己算出来的摆动（含全局风向）。
一旦用 `mix` 替换，球内草就只剩一个静态位移、自己的往复摆动被抹掉 —— 看起来像被编程赋值，
球一过又瞬间弹回原样（用户报的"闪现瞬间回去"）。改成叠加后，草的摆动一直在，
推力衰减的过程就是"慢慢飘回去"的过程。

**恢复速度仍然由尾迹决定**（只有空间剖面的话恢复速度 = 球速）：`pow(1-u, GW_WAKE_DECAY)` 让推力
在球离开后继续存在 ~`GW_WAKE_TAU` 秒并平滑衰减。

### 3.4b 幅度公式（v28：软膝，不许有平台）

v27 及以前用的是 `amp = lean * (1 - e^-hl)`。它有一个**硬饱和**：

| strength | hl | amp（lean=0.5） | 相对峰值 | 梯度 |
|---|---|---|---|---|
| 1 | 1 | 0.316 | 63% | 0.184 |
| 2 | 2 | 0.432 | 86% | 0.068 |
| 4 | 4 | 0.491 | **98.2%** | 0.009 |
| 8 | 8 | 0.500 | **99.97%** | 0.000 |

`strength` 一大，整个环心就钉在 `lean` 上：**草到顶了就不再随波前变化 = 僵直**。

v28 改成有理软膝：

```glsl
#define GW_PUSH_CAP 1.60                       // 软上限（格），不是平台
float mag = lean * hl;
float amp = GW_PUSH_CAP * mag / (GW_PUSH_CAP + max(mag, 0.0));
```

| strength | hl | amp | 梯度 |
|---|---|---|---|
| 1 | 1 | 0.381 | 0.290 |
| 4 | 4 | 0.889 | 0.099 |
| 8 | 8 | 1.143 | 0.041 |
| 16 | 16 | 1.333 | 0.014 |

一直还在长、梯度也一直存在（同强度下比旧公式大 5 倍以上），所以不会出现"顶到上限僵住"。
上限只是渐近线 `GW_PUSH_CAP`，避免 v19 那种"把草拉成丝"（3.4 格 × 二格高顶端 ×2 = 6.8 格）。
IRP 用同一个式子（`mag = GW_IRP_LEAN * fl`）。

### 3.5 风球剖面（v30 定稿：指数 × 紧凑窗）

```glsl
#define GW_TAU      0.35   // 回落时间常数 τ：掉到 5% 约用 0.74τ
#define GW_TAIL_MAX 1.00   // e 折宽度上限（×R）；<=1 保证球心处严格为 0

float dd = dist / r - 1.0;                                 // >0 球外，<0 球内
float L  = clamp(spd * GW_TAU / r, shell, GW_TAIL_MAX);     // e 折宽度（×R）
float u  = abs(dd) / L;
float band = exp(-3.0 * u) * max(0.0, 1.0 - u * u);         // ← 全部内容
float infl = pow(band, clamp(e, 0.5));
```

`spd` = **波前速度（标量）** = |球心速度| + |半径变化率|，Java 侧按帧差算完再过
0.15 秒 EMA（`FilmWindCollector.frontSpeed`）。

**为什么这样就不顿**：波前走完 `L×R` 格正好花 `τ` 秒 → 衰减时间与半径、速度都无关；
而整条剖面只是位置和标量的连续函数，**没有事件、没有阈值、没有方向投影**
——和包自己的噪声场同一性质（"windX 为什么丝滑"就是这个原因）。

**为什么要"指数 × 紧凑窗"（v30 修的）**：

| u（相对 L） | v28 `1-smoothstep` | **v30 `exp·窗`** | v29 纯指数 |
|---|---|---|---|
| 0.10 | 0.972 ← 钉在峰值 | **0.733** | 0.741 |
| 0.30 | 0.784 | **0.370** | 0.407 |
| 0.50 | 0.500 | **0.167** | 0.223 |
| 0.90 | 0.028 | **0.013** | 0.067 |
| 1.00 | 0 | **0** | 0.050 ← 回不到原样 |
| 2.00 | 0 | **0** | 0.003 |

- `1-smoothstep` 在峰值处导数为 0 → 离开后力长时间贴在最大值（10% 时还有 97%），中段才掉；
- 纯指数尾巴无限长 → 远处永远留一点残余，而且 `GW_TAIL_MAX=1.5` 时球心还有 13.5%
  → **草永远回不到原样**；
- 现在乘上 `max(0, 1-u²)`：`|dd| ≥ L` 处**严格为 0**，`L ≤ 1` 时球心也是 0，u<1 之内仍先快后慢。

实测形状（τ=0.35、波前 4 格/秒、R=3 → L=0.47）：

| 经过时间 | 0.087s | 0.175s | 0.252s | 0.35s |
|---|---|---|---|---|
| 剩余力 | 0.44 | 0.17 | 0.056 | **0** |

**v24~v26 为什么顿**（三次踩坑记录，别再回去）：

1. v24：`mix(wave, 径向方向, blend)` —— 把包自己的摆动**赋值**掉，离开时 blend 归零就跳。
2. v25：用逐 tick（20Hz 阶跃）的 `(cur-prev)` 当速度，还 `smoothstep(0.6,2.5,|v|)` 切"动没动"
   → 尾迹长度/方向每秒跳 20 次。而且尾迹是**空心**管，草被扫过后正好落在中轴（壳剖面=0）→ 瞬间归零。
3. v26：改实心气柱 + 方向沿速度，还是靠逐 tick 速度，且**内外两侧宽度不对称**
   （内宽 L、外宽 shell）→ 球离开时释放只有 0.22 秒。

实测量化（v27 那版 smoothstep，R=3、波前 4 格/秒、τ=0.45，60Hz 逐帧模拟）——**只用来证明"没有逐帧跳变"**：

| 情形 | 逐帧最大跳变 | 峰值后衰减到 5% |
|---|---|---|
| 理想（有状态） | 0.024 格 | 0.42 s |
| v27（波前宽度） | 0.024 格 | 0.42 s |
| 速度 20Hz 阶跃、无 EMA | 0.049 格 | — |
| 速度 20Hz 阶跃 + EMA 0.15s | 0.025 格 | — |

膨胀环情形（球心不动、半径 6 格/秒和 12 格/秒）：衰减时间都是 0.42 s ✓ 与速度无关。
形状对比（v28 smoothstep vs v29 指数）见 §3.5 的表，或在 `wind_demo.html` 里拖动 τ 直观看。

### 3.6 已废弃的尾迹方案（v24~v26，仅作记录）

v24~v26 用「沿速度拖一条气管」来制造时间衰减，全部被 v27 的「波前宽度」取代。
保留这段只是为了别再走回头路：尾迹要么空心（草落在中轴上→瞬间归零），要么实心但仍靠逐 tick 速度（→20Hz 阶跃顿挫），而且内外两侧宽度不对称会让释放只有 0.2 秒。

**层级关系（关键）**：风球是**叠加**在全局风之上的，全局风向永远在下面：

```glsl
wave = ApplyWindToWave(wave, WIND_LEAN_FOLIAGE);                    // 全局风向（永远生效）
...
wave.xz += push;                                                     // v25 起：只加不改
```

- `GrassWaveApply` 里 `hl < 1e-5`（球管不到）→ **原样返回**，全局风向/包自己的摆动一点不改；
- 管的到 → **加**一个推力矢量，绝不 `mix` 掉原来的摆动（v24 的错，见 §3.5）；
- `0.5 = WIND_LEAN_FOLIAGE(5.0) × 后面那句 wave *= 0.1`（本函数插在 `*= 0.1` 之后，单位是"格"）；
- 幅度 `cap*mag/(cap+mag)`（v28 软膝，详见 §3.4b）：小值近似线性、大值渐近 `GW_PUSH_CAP`，不会到顶僵住；
- **只做水平**：有意不加"垂直气流"。球心的 `f.y` 会把二格高植物的上段一路往上推，
  看起来像"草不断向上长"，所以只保留地表水平外推，垂直方向只有 `GW_DIP` 下沉。

多球重叠 = 力矢量相加；上限默认 8（设置项 `max_spheres` 可调 0~8，0 = 关闭）。

---

### 3.4 历史：v19~v26 修过的连续性问题（部分已被 v27 取代）

| 症状 | 原因 | 修法 |
|---|---|---|
| 球扫过时边缘一圈硬边 | 球面外侧是**线性**收尾，`x=1` 处两边导数不同 → 硬拐点 | 外侧改 `1.0 - smoothstep(1.0, 1.0+GW_SKIN, x)`（x=1 处导数为 0） |
| 球正好在草**正上方**时有一下跳 | `GrassWaveApply` 在 `hl<1e-5` 时直接 return，但 `lift` 没乘 blend → `clamp(f.y*GW_LIFT)` 从 0 跳到满值 | `lift` 也乘 `blend`，并且 `blend` 用**合力大小** `smoothstep(0,1,length(f))` |
| 开菜单 / 暂停后关掉菜单，草"啪"一下回来 | `waveCount` 从 1 硬切到 0（250ms 过期） | `WaveRegistry` 改成**淡出**：过期后 250ms 内强度滑到 0，数量最后才归零 |
| 调风向时草突然换一张噪声（IRP） | 风向直接插进了阵风噪声的采样坐标 | 用 `mix(原版固定方向, 风向, blend)` + `WIND_GUST_LENGTH` 保持风速（见 §3.1） |

另外 `blend` 从 `min(hl,1.0)` 换成 `smoothstep(0,1,fl)`：`min` 在 `hl=1` 处有折点，
`hl` 跨过 1 的时候会有一点点"卡"，`smoothstep` 两端导数都是 0，越过 1 时无感。

### 3.5 IRP 的数值换算（为什么不能照抄 Complementary / test 的常数）

两边的管线结构不同，**同样意义的"强度 1.0"落到位移上差 1 个数量级**：

| | Complementary | IterationRP |
|---|---|---|
| 位移语句 | `playerPos.xyz += wave * waveMult;` | `worldPos.xz += (offset + lean) * windStrength;` |
| 倒伏量 | `WIND_LEAN_FOLIAGE(5.0) × 0.1` = **0.5 格** | `WIND_LEAN_BASE × windStrength` |
| `windStrength` | 不存在 | `(噪声×0.85+0.15) × lightWeight² × grassWeight × GRASS_AMPLITUDE`<br>典型 ≈ 0.575 × 1 × 1 × 1.0 |
| 高度权重 | `waveMult`：下段 1.0、上段 1.0→2.0 | `grassWeight`：原版 0.6 / 1.2 |

换算（v19）：

1. **高度剖面**：把 IRP 的 `grassWeight` 从 `0.6 / 0.6+0.6` 改成 `1.0 / 1.0+1.0`
   → 变成 `0 → 1.0 → 2.0`，与 Complementary 的 `FOLIAGE_UPPER_STRETCH = 1.0` 完全同一条直线。
   （0.6 那套的斜率只有 Complementary 的 60%，上段看起来就是不弯。）
2. **倒伏量**：`WIND_LEAN_BASE` `0.0539 → 0.75`
   （0.75 × 典型 windStrength 0.575 ≈ 0.43 格，噪声峰值时 ≈ 0.75 格，顶端 ×2 ≈ 1.5 格，
   与 Complementary 的 0.5 / 1.0 格同一量级。原来的 0.0539 是"原版固定倾斜向量长度"，
   完全没算 5.0×0.1 那套换算，所以小 18 倍 —— 表现就是"不变形"。）
3. **风球径向**：v32 起推力以「格」为单位**直接相加**（`GrassWavePush`，只乘 `grassWeight`），
   幅度 `GW_IRP_PUSH_LEAN = 0.50` 格，与 Complementary 的 `lean 0.5` 同一量纲（见 §3.5b）。

改动这三个数时记住：**IRP 里所有水平量都要再乘一次 `windStrength`（≈0.575）**，
Complementary 里不用。想让两边视觉一致，IRP 的常数 ≈ Complementary 常数 ÷ 0.575。

### 3.5b IRP 的风球推力为什么必须「按格相加」（v32）

IRP 的 grass 分支是这么写的：

```glsl
vec2 uv = (worldPos.xz + timer * vec2(5.0, -1.0)) * 0.05;
float windStrength = BicubicBlurTexture(uv) * 0.85 + 0.15;   // ← 噪声采样坐标随 timer 滚
windStrength *= lightWeight * lightWeight;                    // ← 光照
windStrength *= grassWeight * GRASS_AMPLITUDE;                // ← 高度权重 + 设置
...
uv = uv * (4.0 + 4.0*isWheats) + timer * vec2(-2.0, 2.0) * 0.2;
float rand = BicubicBlurTexture(uv);                          // ← 又一个滚动噪声
worldPos.xz += (offset + lean) * windStrength;
```

**`windStrength` 每帧都在变**（gust 噪声在滚），而且因光照、`GRASS_AMPLITUDE`、高度而变。
把风球推力塞进 `grassWave` 再乘它，就同时踩三个坑：

| v30/v31 的写法 | 症状 |
|---|---|
| 推力 × `windStrength` 里的滚动噪声 | 推力随噪声抖 → **抽搐** |
| 推力 × `lightWeight²` | 阴影里推力变弱 |
| 推力 × `GRASS_AMPLITUDE` | 改个设置幅度全变（v30 固定 0.87 时相当于环境风 6~7 倍） |

v32 起推力**以「格」为单位直接相加**，只单独乘高度权重 `grassWeight`：

```glsl
worldPos.xz += grassWave * windStrength;                          // 原包自己的风（保持原样）
worldPos.xz += GrassWavePush(worldPos.xyz, grassWeight);          // 风球推力（格）

vec2 GrassWavePush(vec3 worldPos, float heightWeight) {
    vec2 f = GrassWaveForce(worldPos - cameraPosition).xz;
    float fl = length(f);
    if (fl < 1e-5) return vec2(0.0);
    float mag = GW_IRP_PUSH_LEAN * fl;                            // 0.50 格
    float amp = GW_PUSH_CAP * mag / (GW_PUSH_CAP + max(mag, 0.0));
    return (f / fl) * (amp * heightWeight);                       // 底端 0 → 顶端 0.38 格
}
```

- 幅度与 Complementary 的 `lean 0.5` 同一量纲，软膝后 ≈ 0.38 格，两边一致；
- 高度剖面只来自 `grassWeight`（0 → 1.0 → 2.0），和 `waveMult` 同一条直线；
- 与噪声、光照、`GRASS_AMPLITUDE`、`WIND_DIR` 全部解耦 → 不抽、不随设置漂移；
- 想更含蓄/更猛只改 `GW_IRP_PUSH_LEAN`：0.35 / 0.50 / 0.80。

## 4. 补丁器`.gw` 是自定义 DSL（不是正则）：

```
@target / @name / @version     头信息（@version 必须等于 Patcher.VERSION，否则拒绝）
@file 内部路径                 整文件写入
<<<
内容
>>>

@swap 内部路径                 精确字符串替换（逐字符一致）
<<<
原文
>>>
<<<
替换后
>>>

@swap-optional 内部路径        同上，但未命中不算失败（只给"包可能已自带"的改动）
<<<
原文
>>>
<<<
替换后
>>>
```

规则：
1. 源包**只读**，只复制成 `<包名>_GrassWave`；
2. 任何一条规则未命中 → **删除整个副本**并报错（不留半成品）；
3. 补丁路径做 `normalize + startsWith` 校验（防 `../` 逃逸）；
4. 保留源文件的 CRLF/LF；
5. 成功后写 `grasswave.marker`（版本 + 补丁名 + 源包）；设置页会对比版本，过期会提示重打；
6. 开机不自动执行，只在设置页点「一键补丁」；**不自动重载光影**（要求里明确不要）。

### 4.0 匹配逻辑：看**包内部结构**，不看名字

这是为什么"光影怎么改名都不会匹配不到"：

| 环节 | 依据 | 改名字影响吗 |
|---|---|---|
| 找候选包 | `Patcher.listShaderpacks()` 直接列 `shaderpacks/` 里每个**目录 / `.zip`**，不猜名字、不写正则、不排序猜测 | ❌ |
| 选补丁 | 玩家在列表里手选 `.gw`，**不自动推断**是哪个包 | ❌ |
| 匹配 | 在包**内部固定相对路径**（如 `shaders/Lib/IndividualFunctions/WavingPlants.glsl`）里做**逐字符子串**匹配（`@swap`）或整文件写入（`@file`） | ✅ 压缩包名 / 文件夹名随便改都不影响 |
| 产物 | 复制成 `<源包基名>_GrassWave` 目录（zip 会先解压） | — |
| `@target` / `@minpack` / `@tested` | **只用于显示**，不参与匹配 | ❌ |

所以补丁"不适用"只可能是因为**包内部那几句原文变了**（换大版本 / 被人改过），
而那时它会删掉副本并报出是哪一句没命中 —— 不会留下一个看起来正常、其实半成品的光影包。
（一处例外：`@swap-optional` 是"包已自带"的修饰性改动，未命中不算失败。）


### 锚点（已离线验证 4 个组合全命中，v33 实际跑过）

| 包 | 结果 |
|---|---|
| ComplementaryUnbound_r5.9.3.zip | 10 ok / 0 miss |
| ComplementaryReimagined_r5.8.1.zip | 10 ok / 0 miss |
| ComplementaryUnbound_r5.9.3_IRLights（私有包） | 10 ok / 0 miss |
| IterationRP-Shaders-All-Versions-v0.8.26.zip | **12** ok / 0 miss |

**补丁支持的最低版本**写在 `.gw` 头部，设置页直接显示（`@minpack` / `@tested`）：

| 补丁 | `@name`（列表里显示） | `@minpack` | `@tested` |
|---|---|---|---|
| `complementary.gw` | `Complementary（最低 r5.5+）` | **r5.5+**（Unbound / Reimagined 通用） | r5.9.3 / r5.8.1 |
| `iterationrp.gw` | `IterationRP（最低 v0.8.26+）` | **v0.8.26+** | （不写，最低版本即验证版本） |

`@minpack` 是"锚点最早出现在哪个版本"，不是"只能打这个版本"：只要包里那几句原文还在，
更新的版本也能打；打了不合适的话补丁器会**删掉副本**并报出是哪一句没命中（不会留半成品）。

`complementary.gw` 的 8 条规则：

| # | 类型 | 位置 | 锚点 |
|---|---|---|---|
| 1 | file | `lib/misc/windControl.glsl` | 全局风向（整文件写入） |
| 2 | file | `lib/misc/grasswave.glsl` | 风球（整文件写入） |
| 3 | swap | `lib/common.glsl` | `#define WAVING_I_RAIN_MULT 100 //[...]` → 后面加 WIND_DIR_X/Y/Z |
| 4 | swap | `wavingBlocks.glsl` | `vec3 GetRawWave(in vec3 pos, float wind) {` → 前面插两个 include + `FOLIAGE_UPPER_STRETCH` |
| 5 | swap | `wavingBlocks.glsl` | `wave.z = wave.z * 8.0 + wave.y * 4.0;` → 后面加全局风向（Foliage） |
| 6 | swap | `wavingBlocks.glsl` | `wave *= 1.0 - inSnowy; ...` → 后面加全局风向（Leaves） |
| 7 | **swap-optional** | `wavingBlocks.glsl` | `else if (mat == 10021) { DoWave_Foliage(..., 1.0);` → 上段拉伸 |
| 8 | swap | `wavingBlocks.glsl` | `    playerPos.xyz += wave * waveMult;` → 前面插 `GrassWaveApply(...)`（**命中 2 处**） |

`iterationrp.gw` 的 12 条规则：

| # | 类型 | 位置 | 锚点 |
|---|---|---|---|
| 1 | file | `Lib/IndividualFunctions/WindControl.glsl` | 全局风向（整文件写入，含 `WIND_LEAN_BLOCKS` 等手感常数） |
| 2 | file | `Lib/Misc/grasswave_irp.glsl` | 风球（整文件写入） |
| 2.5 | swap | `Lib/Settings.glsl` | `  //#define WAVING_PLANTS` → **强制打开**（见下方 ★） |
| 3 | swap | `Lib/Settings.glsl` | `//Water-----` → 前面加 WIND_DIR_X/Y/Z |
| 4 | **swap**（v33 新增） | `WavingPlants.glsl` | `#if WAVING_RANGE < 999 / windStrength *= saturate(...)` → 存进 `float windFade` |
| 5 | swap | `WavingPlants.glsl` | `void WavingPlants(...){` → 前面插两个 include |
| 6 | swap | `WavingPlants.glsl` | 树叶那行 `* vec3(1.0, 0.5, 1.0)` → `* GetWindSwayDir(vec3(1.0, 0.5, 1.0))` |
| 7 | swap | `WavingPlants.glsl` | `float grassWeight = step(...)` + 两个 0.6 分支 → 保留原数字，**后面加 `heightWeight`** |
| 8 | swap | `WavingPlants.glsl` | `worldPos.xz += (offset + ...) * windStrength;` 两行 → 摆动 + 倒伏(格) + 风球 + 正确的竖直项 |
| 9 | swap | `lang/en_us.lang` | `option.LEAVES_AMPLITUDE=...` → 追加 WIND_DIR_* 的英文注册 |
| 10 | swap | `lang/zh_cn.lang` | `option.LEAVES_AMPLITUDE=树叶摆动幅度` → 追加 WIND_DIR_* 的中文注册 |
| 11 | swap-nolf | `shaders.properties` | `sliders=` 前面加 WIND_DIR_X/Y/Z |

**v33 删掉的那条规则**（别再加回来）：`vec2 uv = (worldPos.xz + timer * vec2(5.0, -1.0)) * 0.05;`
→ 换成 `timer * mix(vec2(5.0,-1.0), 风向*WIND_GUST_LENGTH, blend)`。那就是"抽搐"的根因，
详见 §3.1b。**现在这一行完全没被补丁碰过，保持原版。**

**★ IRP 必须打开 `WAVING_PLANTS`（v18 已由补丁强制打开）**

IRP 的 `Lib/Settings.glsl` 默认是 `//#define WAVING_PLANTS`（注释掉的），而
`Lib/Programs/Gbuffers/Terrain_VS.glsl` 里 **include 和调用都被 `#ifdef WAVING_PLANTS` 包着**：

```glsl
#ifdef WAVING_PLANTS
    #include "/Lib/IndividualFunctions/WavingPlants.glsl"
#endif
...
#ifdef WAVING_PLANTS
    WavingPlants(worldPos, g_blockLight.y);
#endif
```

所以不打开这个开关，补丁注入的代码**根本不会进编译** → 表现就是"IRP 完全没一点效果"。
Iris 的选项文件（`shaderpacks/<包名>.txt`）对这个新包名是空的（只有 `INFO_1=1`），
不会继承原包设置，所以只能由补丁自己把默认值打开。

`SHADOW_WAVING_PLANTS` **保持默认关闭**（IRP 自己的性能选项；打开后阴影贴图里的草也会摆，
但会额外增加顶点开销，还在 PT 体素化路径里生效）。需要摆动阴影就去 IRP 选项里手动开。

两种"不算失败"的情况：
- **幂等**：`from` 找不到但 `to` 已经在文件里 → 记 `already`，算通过（重复打补丁不会报错）。
- **`@swap-optional`**：`from`/`to` 都没有也放过（记 `optional skip`）。只给第 7 条用 ——
  原 test 包本来就自带 `FOLIAGE_UPPER_STRETCH`，逐字匹配不可能命中（它的注释不同）。

除此之外任何一条不命中 → **删除整个副本**并报错。

因为锚点建在"包自己的最终位移 / 自身语句"上，所以公共包、IRLights 私有包、原 test 包都能打，
而且打完是同一套效果（不是自成一套）。

已打过 IRLights 的 **IRP** 包（`IterationRP-v0.8.26-GrassWaving-test`）锚点不同，会被拒绝并删除副本 ——
这是设计行为，用原始公共包打即可。

---

## 5. 设置页

`grasswave` 页 / `general` 分类，全部中文（`RegisterL10nEvent`）。

**BBS 设置项只有两个**（就是真正需要手调的）：

| 设置项 | 键 | 说明 |
|---|---|---|
| 显示线框球 | `show_guides` | 编辑器和场景里画线框（`FormRenderType.PREVIEW` + `ENTITY`） |
| 风球数量上限 | `max_spheres` | 0~8，默认 8 |

下面的**补丁面板**（`UIPatcherSection`，v33 改成列表式，抄 irlite）：

```
光影补丁 v33                          [刷新] [打开目录]
源包
┌──────────────────────────────────────────────────┐
│ ComplementaryUnbound_r5.9.3.zip                  │  滚动列表（h=80）
│ IterationRP-Shaders-All-Versions-v0.8.26.zip      │
└──────────────────────────────────────────────────┘
补丁
┌──────────────────────────────────────────────────┐
│ Complementary（最低 r5.5+）                       │ （h=52）
│ IterationRP（最低 v0.8.26+）                      │
└──────────────────────────────────────────────────┘
最低 r5.5+ · 已验证 r5.9.3 / r5.8.1        ← 版本对不上时这行变红
[一键补丁]
完成：xxx_GrassWave（光影菜单里选它）       ← 成功绿 / 失败红
```

* 每个光影包 / 补丁**不再是按钮**，列表点一下就选中（包一多也不会刷满整页）；
* 选中态、上次结果保存在 `config/grasswave/patcher.txt`（`pack=` / `patch=`），
  不占 BBS 设置项（以前的 `source_pack` / `patch_name` / `status` 是三个文本输入框，纯冗余）；
* 「最低支持版本」来自 `.gw` 的 `@minpack`，改补丁不用改 Java；
* 文案只有这些：`源包` `补丁` `最低…·已验证…` `一键补丁` `完成：…`，没有长句。



---

## 6. 编译 / 校验 / 安装

### 6.1 准备本地依赖（第一次必做）

BBS 和 Iris 的 jar **不随仓库分发**，需要你自己下载后填路径：

```bash
cp local.properties.example local.properties   # Windows: copy
```

```properties
# local.properties（不会进仓库）
bbs_jar=D:/你的实例/mods/bbs-2.7-1.20.1.jar
iris_jar=D:/你的实例/mods/iris-1.7.6+mc1.20.1.jar
```

也可以用环境变量 `BBS_JAR` / `IRIS_JAR` 代替（优先级低于 `local.properties`）。

### 6.2 编译

```bash
export JAVA_HOME=/path/to/jdk17        # 需要 JDK 17
./gradlew remapJar                     # Windows: gradlew.bat remapJar
```

产物在 `build/libs/grasswave-1.1.0.jar`，复制到 `mods/` 即可。

- 只跑 `jar` 不会更新 `build\libs`（Loom 里最终产物由 `remapJar` 产出）。
- 编译时只有一条 unchecked 警告（Iris API 泛型擦除），没有错误。

### 6.3 校验

两个脚本都是纯标准库、路径相对脚本自身解析，在哪跑都行：

```bash
python verify_patch.py         # 补丁锚点是否还命中（需要 shaderpacks 目录，见下）
python check_both_packs.py     # 两份 .gw + Java + jar 是否同步（51~59 项）
```

`verify_patch.py` 找不到光影包目录时会提示并跳过：

```bash
# Windows
set GRASSWAVE_PACKS=D:\你的实例\shaderpacks
# Linux / macOS
export GRASSWAVE_PACKS=~/.minecraft/shaderpacks
```

改完 `.gw` 一定要跑这两个脚本再进游戏。

---

## 7. 进游戏后按这个顺序验证（不要凭感觉）

1. `logs/latest.log` 搜 `bbs-client-addon loaded` + `bbs-addon loaded`。
2. 每次加载光影都应出现 `[GrassWave] injected shader uniforms (wave1..wave8 X/Y/Z/R/S/E/T/Spd + waveCount)`
   —— **旧版就是这里只出现一次，所以完全没效果**。
3. 设置页 → grasswave → 在**源包列表**里点包 → 在**补丁列表**里点补丁 → 「一键补丁」→ 结果那行是绿的。
   （列表里补丁后面跟着「· 最低 r5.5+ / v0.8.26+」，对不上就别打。）
4. 光影菜单里选 `..._GrassWave`。
5. 胶片里放一个风球（表单列表「风球」分类），半径 3、强度 1、壳体锐度 1.5。
   **这一项顺带验证图标修复**：表单列表里风球那一格应该是蓝色的球，不是齿轮/空白。
6. 打开"显示线框球"，确认线框球心 == 实际吹风的位置（这条能一眼判断球心对不对）。
7. 还没效果就在 `shaders/lib/misc/grasswave.glsl` 里把 `GrassWaveApply` 的返回值改成
   `wave + vec3(0.0, 2.0, 0.0)` 做一次"能抬高就是 uniform 通了"的判定。
8. 光影设置里应该能看到三个新选项 `WIND_DIR_X / WIND_DIR_Y / WIND_DIR_Z`（默认 0.0）；
   调成 (1.0, 0.0, 0.0) 时所有草应该整体朝 +X 倒 —— 这是全局风向曲线在生效。
9. 找一株**二格高**的植物（向日葵 / 丁香 / 玫瑰丛 / 牡丹）：调 WIND_DIR 时它的上半段应该是
   **被拉弯**的，不是整根平移；如果只平移，说明第 7 条规则（`@swap-optional`）没打上。
10. **丝滑检查**：把 `WIND_DIR_X` 从 1.0 慢慢拉到 0.0 再拉回来 ——
   草应该连续地立起来 / 倒下去，中间不能"咔"一下；开 ESC 菜单再关掉，草不能瞬间跳回原版。
11. **IRP 专项（v33 修的就是这三条）**：
    * 设置页选 `IterationRP-...-v0.8.26.zip` + `iterationrp.gw` 打一次，光影里应看到 `WIND_DIR_X/Y/Z`；
    * **不抽搐**：把 `WIND_DIR_X` 从 0 拉到 2 再拉回 0、来回几次，草的噪声图案不能"抽"过去，
      也不能一伸一缩地呼吸 —— 应当只是稳稳地倒伏 / 立起（“拉伸”是恒定的，不随 gust 噪声起伏）；
    * **拉得动、够高**：`WIND_DIR_X = 1.0` 时单格草顶端约倒 0.5 格、二格高植物上段顶端约 1.0 格，
      和 Complementary 打同一个包同一段曲线看起来应当基本一致（"草没被压矮"）；
    * **远处淡出**：`WAVING_RANGE` 默认 64，48~64 格之间草应该"倒伏和摆动一起淡"，不能只剩倒伏。
12. **幅度上限检查**（v28 修的）：把风球 `strength` 调到 6~8，草应该继续被推得更远，
   而不是顶在同一个角度不动（v27 的 `1-e^-hl` 会在 hl≈4 时变成平台 = 僵直）。

---

## 8. 已知限制（写清楚，不留坑）

1. **1 帧延迟**：`RENDER_AFTER` 在本帧地面画完之后跑，所以风球数据比画面晚 1 帧（60fps 下无感）。
2. **球心用 actor 位置 + form 位移**；`replay.relative`/锚点模式下的坐标没参与计算（风球用不到）。
3. **IRP 的 `WIND_DIR_*` 声明**在 `Lib/Settings.glsl`，同时在 `shaders.properties` 的
   `sliders=` 里注册、`lang/en_us.lang` + `lang/zh_cn.lang` 里各写一条
   （所以 Iris 原生界面也看得到；BBS 光影曲线靠 `#define` + lang 解析，两套都要有）。
4. **IRP 已经打过 IRLights 的包会被拒绝**（锚点不同），用原始公共包。
5. 编译时 `CustomUniformsBuilderMixin` 的 `List<CachedUniform>` 有一处 unchecked 警告，是 Iris API 的擦除导致的，无副作用。
6. `MAX = 8` 在 Java（`WaveRegistry.MAX`）、两份 `.gw` 的 uniform 声明里各写了一次；
   改数量必须三处一起改，并把 `Patcher.VERSION` 和 `.gw` 的 `@version` 一起 +1。
7. `WIND_DIR_*` 的取值列表（-10.0~10.0，步长 0.1，201 个）**已经直接写死在 `.gw` 里**。
   要改范围/步长，得重新生成这一串列表（旧的生成脚本已删除，见 git 历史或按同样的格式生成）。
8. `FOLIAGE_UPPER_STRETCH` 只作用于 `mat == 10021`（原版二格高植物上半段）。
   模组/资源包自定义的 double_plant 如果走别的 mat，不会被拉伸。

---

## 9. 版本简史（为什么现在是这个样子）

| 版本 | 改了什么 | 踩的坑 |
|---|---|---|
| v19 | 球内径向"接管" | `min(hl, 3.0)` 归一化 → 一堵墙 + 断崖 |
| v21 | 幅度封顶 `lean*(1-e^-hl)` | 这个上限在 v28 被发现会"僵直" |
| v22~23 | 薄壳剖面 + `shell` 参数化 | 薄壳必然"球一过就恢复"= 闪现 |
| v24 | 速度尾迹（方向 + u 投影） | 用 `mix` 把包自己的摆动**赋值**掉 → 离开时跳 |
| v25 | 改成 `wave.xz += push`（只加不改） | 尾迹仍靠逐 tick 速度 |
| v26 | 实心气柱 + 沿速度方向 | 内外宽度不对称 → 释放只有 0.2 秒 |
| **v27** | **一条 smoothstep：半宽 = 波前速度 × τ / R** | 波前走 L×R 格正好 τ 秒 → 衰减时间恒等于 τ，且全是连续量 |
| **v28** | **幅度软膝 `cap*mag/(cap+mag)`** | 删掉 `1-e^-hl` 的平台，强度再大也继续变化 |
| **v29** | **回落曲线改指数 `exp(-3|dd|/L)`，τ 0.45→0.35** | `1-smoothstep` 峰值处导数为 0 = 力长时间钉在最大值，观感"维持在最大很慢" |
| **v30** | **指数 × 紧凑窗 `max(0,1-u²)`，`GW_TAIL_MAX` 1.5→1.0** | 纯指数尾巴无限长 + 球心有 13.5% 残余 → 草永远回不到原样 |
| **v31** | **IRP 推力改为「环境倒伏量 × 3.0」，删掉固定 `GW_IRP_LEAN 0.87`** | 推力被 `windStrength` 二次放大 = 环境风的 6~7 倍（见 §3.5b） |
| **v32** | **IRP 推力改成「格」为单位直接相加，只乘 `grassWeight`** | `windStrength` 里的 gust 噪声每帧在滚 → 推力抽搐（见 §3.5b） |
| **v33** | **IRP 全局风向：噪声采样方向不再跟风向、倒伏按「格」直接加不乘 `windStrength`、删掉 `cos(\|倒伏\|*2)` 竖直项、`heightWeight` 换成与 comp 同一条直线** | 抽搐 + 拉伸量对不上 comp（见 §3.1b / §3.2）；另外设置页改列表、补丁加 `@minpack`、修风球图标（`Icon` 的 `textureW/H` 默认 256 → 只取到透明角落） |

三条铁律（改代码前先看）：

1. **只加不改**：绝不 `mix` 掉光影包自己算的 `wave`。
2. **只有连续量**：不要用逐 tick 的 `(cur - prev)` 当速度，不要用阈值切"动没动"。
3. **回落必须"先快后慢"**：用指数，不要用峰值处导数为 0 的 smoothstep；
   幅度也不许有硬平台（软膝，不是 `min`）。

v33 追加两条（IRP 全局风专属）：

4. **风向不许进噪声采样坐标**：`uv = (worldPos.xz + timer * 常数方向)`。
   `timer` 是几千秒量级，方向一变噪声场就平移几千格 → 抽搐。
5. **倒伏量按「格」直接加**：不乘 `windStrength`（那是被 gust 噪声 + 光照 + 设置调制的量），
   竖直方向也不要拿倒伏量去算 `cos()`（0.5 格倒伏 = `cos(1.5)-1 ≈ -0.93` = 草被压矮半格）。


