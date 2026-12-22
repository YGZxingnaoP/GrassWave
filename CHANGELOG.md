# Changelog

All notable changes to **GrassWave（风吹草动 / WindStir）** are documented in this file.

---

## [1.1.4] - 2026-12-21

> **⚠️ 升级说明（需重打补丁，兼容 `v1.1.2 / v1.1.3` 关键帧）**
> 1. **补丁版本升级至 `v45`**：本次将全局风曲线与风箱重构为**统一合风场**，彻底修复两套风叠加与局部替换时的多项冲突，**必须**在 BBS 设置 → `风球 / 风箱（GrassWave）` → 点击 **「一键补丁」** 重新生成 `*_GrassWave` 光影副本并重载光影。
> 2. **完全兼容旧工程关键帧**：无需改动现有全局风、风球、风箱关键帧；注意开启「局部替换（`replace = 开`）」的风箱现在直接按自身强度接管全局风（不再与全局风双重叠加，且设 `windStrength = 0` 可充当避风罩）。

### Fixed（修复）
- **【核心 · Complementary】叠加风箱把全局风倒伏量误砍 65%**：将 Complementary 植被分支的全局风、风箱与风球统一收拢至 `GrassWaveApply`，仅对纯原版摆动 `wave.xz` 做单次梳风，不再错误投影已加入的全局风倒伏量，两份光影包叠加结果完全一致。
- **【核心】「局部替换（`replace = 开`）」风力双重叠加（1 + 1 = 2）与麦浪打架**：替换模式风箱不再同时写入 `fadd`，改为在箱内按权重平滑将全局风（方向 + 强度 + 全局阵风）完整替换为风箱自身风场（方向 + 强度 + 箱内阵风），且箱内设为 `windStrength = 0` 时可作为**避风罩**把全局风平滑归零。
- **替换模式弱风箱（`|windStrength| < 1.32`）把全局风拧成侧风**：移除遗留的 `GW_REGION_WIND_SCALE = 0.76` 与 `min(vlen, 1.0)` 截断，按真实占空 `occRep` 归一化并走水平 XZ 平面 `atan` SLERP，任意强度的替换风箱都能在箱内准确转向，且支持 `falloff` 锐度调节。
- **反向风抵消时草水平直立却垂直缩进土里**：两份光影包改为先求全局风、风箱与风球的合水平位移 `totalPushXZ`，再统一扣减一次 `length(totalPushXZ) * WIND_DIP`，反向风抵消时草恢复完整高度。
- **原版摆动被双重梳风（`0.35²`）压僵硬**：全局风与风箱先合并成统一合风向量 `gwNetWind`，只沿合风方向做**一次**侧向压窄（`×0.35`），垂直方向叠加不再把两个轴同时压扁。
- **统一两套风的强度曲线、垂直抬升倍率与停用淡出**：
  - 消除弱风区间（`0 < strength < 1`）全局风按平方衰减导致的 2 倍强度差，全局风与风箱现保持一致线性手感。
  - 统一全局风与风箱的垂直抬升倍率（`WIND_LIFT_SCALE = 0.25`），保证同参数全局风与替换风箱之间零接缝。
  - `RegionRegistry` 将单风箱停用与停播淡出权重移至 `rg{i}Vel.w` 并平滑衰减离箱 `gust`，消除替换风箱中途关闭时先归零再瞬切回全局风的跳变。

---

## [1.1.3] - 2026-12-21

> **⚠️ 升级说明（需重打补丁，兼容 `v1.1.2` 关键帧）**
> 1. **补丁版本升级至 `v44`**：本次重构了风箱边界衰减曲线并新增移动定向尾流与离箱回弹，**必须**在 BBS 设置 → `风球 / 风箱（GrassWave）` → 点击 **「一键补丁」** 重新生成 `*_GrassWave` 光影副本并重载光影。
> 2. **完全兼容 `v1.1.2` 工程**：所有现有全局风、风球、风箱关键帧无需修改，仅在风箱 `WindRegionForm` 新增 2 个离箱恢复参数。

### Added（新增）
- **风箱专属离箱恢复参数（仅对 `WindRegionForm` 有效，支持关键帧）**：
  - **`exitFade`（面板：离箱渐退，默认 `0.5`，范围 `0.0 ~ 3.0` 秒）**：控制草离开风箱干涉（风箱移走、缩小或中途停用）后的恢复缓冲时长；设 `0.0` 可随时关闭动态尾流与关闭淡出，仅保留平滑静态软边。
  - **`exitRebound`（面板：离箱回弹，默认 `0.0`，范围 `0.0 ~ 1.0`）**：控制离箱恢复时的欠阻尼弹簧回弹幅度；默认 `0.0` 为纯平滑单调归位（零额外三角函数开销），调大后草回正时会顺惯性轻轻回摆并衰减归零。
- **风箱移动定向尾流（Directional Wake）与缩容包络**：
  - `FilmWindCollector` 接入 BBS 胶片时间轴步进（`getTick() + tickDelta`），保证实时预览与离线导出表现一致；追踪风箱世界速度（加速快跟、急停按 `exitFade` 柔和收尾，传送/跳帧/倒播自动清零防幽灵风带）和缩容包络半长（放大立刻跟上、缩小按 `exitFade` 平滑回缩）。
  - 着色器新增 `GrassWaveWakeS` / `GrassWaveWakeEval`，仅在风箱移动后的**身后一侧**生成平滑恢复尾迹，风箱前方草绝不会被提前吹倒。
- **单风箱独立平滑淡出**：`RegionRegistry` 对中途关闭 `enabled` 或移出上限槽位的风箱按自身 `exitFade` / `exitRebound` 保留短时淡出残影（替换模式强制单调衰减避免方向反转），消除 1 帧硬弹回。

### Fixed（修复）
- **【核心】风箱静态边界“指数悬崖”导致离箱瞬间硬弹回**：`GrassWaveRegionProf` 将外侧衰减剖面由带边界尖折角的 `exp(-3u) * (1 - u²)` 改为起止导数均为 `0` 的平滑 S 曲线 `1.0 - smoothstep(0.0, 1.0, u)`，默认参数下离开箱壁 `0.1 格` 剩余风力从 `59.5%` 提升至 `94.9%`，消除出框暴跌。
- **风箱过渡带侧向梳风按 `prof²` 提前弹开**：修正 `GrassWaveComb`（IterationRP）与 `GrassWaveApply`（Complementary）的 `cover` 计算，按真实风强 `h / profSum` 与 `profSum` 分离计算，让侧向梳风与推力同步平滑退出。

### Changed（调整）
- **Uniform 打包**：`CustomUniformsBuilderMixin` 新增 `rg1Vel .. rg4Vel` 传递风箱局部归一化尾流向量，并复用 `rg{i}Ext.w` 传递 `exitRebound`（总计 **42 个** `vec4` 打包 uniform）。

---

## [1.1.2] - 2026-12-15

> **⚠️ 升级必读（破坏性变更 & 重打补丁）**
> 1. **补丁版本升级至 `v43`**：本次更新大幅重构了着色器风向算法、uniform 打包结构与每顶点性能，**必须**在游戏内 BBS 设置 → `风球 / 风箱（GrassWave）` → 点击 **「一键补丁」** 重新生成 `*_GrassWave` 光影副本，并在光影菜单中重新加载（插件配置面板现在会自动检测旧版副本并置顶标红提醒）。
> 2. **风向参数改为极坐标（不兼容 `v1.1.0` 旧版关键帧）**：
>    - 全局风向曲线由 `WIND_DIR_X / WIND_DIR_Y / WIND_DIR_Z` 更换为 **`WIND_YAW`（水平角） / `WIND_PITCH`（垂直倾角） / `WIND_STRENGTH`（强度，`-10.0 ~ 10.0`）**，并新增阵风曲线 **`WIND_GUST`（幅度） / `WIND_GUST_FREQ`（频率）**（阵风默认 `0.0` 关闭）。
>    - 风箱 `WindRegionForm` 参数由 `dirX / dirY / dirZ` 更换为 **`windYaw` / `windPitch` / `windStrength`**（避开 BBS 实体原生 `yaw / pitch` 轨道），并新增 **`localDir`（随箱旋转 / 局部风向，默认开启）** 与 **`gust` / `gustFreq`（局部阵风，默认关闭）**。
>    - 旧版工程中的全局风曲线和风箱风向关键帧需按新参数重新设置。

### Added（新增）
- **极坐标平滑风向系统**：方向与强度彻底解耦，在时间轴上对 `WIND_YAW` 或风箱 `windYaw` 打关键帧反向旋转（如 `0° → 180°`）时，风向沿圆弧顺滑过渡，**不再先降到 0（停风）再反向起风**；`WIND_STRENGTH` / `windStrength` 同时支持正负双向值（`-10.0 ~ 10.0`）。
- **二阶欠阻尼弹簧行进阵风波浪（草浪 / 麦浪）**：
  - **极简 2 参数（幅度 + 频率）**：全局风新增 `WIND_GUST`（`0 ~ 2`，默认 `0.0`）/ `WIND_GUST_FREQ`（`0.1 ~ 5.0`，默认 `1.0`）；风箱新增 `gust` / `gustFreq` 锚定风箱相对坐标沿风向推进波浪（风箱保持线性推力不限幅）。
  - **阻尼回弹物理**：采用二阶欠阻尼弹簧（$\omega_n=2.4, \zeta=0.22$）对阵风脉冲的 4 阶稳态谐波响应 + 慢速侧向波前微曲，推倒后带惯性回弹并震荡衰减归位，全程 $C^\infty$ 连续无硬截断，告别高频抖动与归零硬切感。
- **风箱「随箱旋转 / 局部风向」（`localDir`）**：开启后风向绑定在风箱局部坐标系，直接给 Form 的 `变换 → 旋转` 打关键帧即可带动箱体与风向同步丝滑转向。
- **补丁版本不匹配醒目提醒**：配置面板自动扫描 `shaderpacks/` 下所有版本与 `v43` 不一致的 `*_GrassWave` 副本，在面板顶部与状态栏标红提示重新打补丁。
- **Fabric Mod 图标**：基于 README 顶部横幅扩方制作 512×512 高清图标 `assets/grasswave/icon.png` 并写入 `fabric.mod.json`。
- **共享补丁生成工具**：新增 `tools/gen_patches.py` 统一维护 Complementary 与 IterationRP 的共享 GLSL 核心。

### Fixed（修复）
- **【核心】风箱旋转方向相反 & 开关线框导致受力区跳变**：修复 `FormWorldCache.toModel()` 调用 JOML 无参 `Quaternionf.conjugate()` 原地篡改缓存四元数的 Bug，改为只读的 `transformInverse()`。
- **负缩放（镜像）与父级切变破坏四元数**：`FormWorldCache` 分解 3×3 基底时执行 Gram-Schmidt 正交化，并对 `det < 0` 的反射矩阵翻正一轴恢复合法右手系 `SO(3)`。
- **编辑预览串读世界缓存 & 多 Actor 互相覆盖**：`FormWorldCache` 改为 `(entity, form)` 双层索引；编辑预览态不再读取世界缓存。
- **出屏超过 500ms 丢失风箱旋转与平移**：`FilmWindCollector` 兜底路径改用 BBS `FilmMatrices.getMatrixForRenderWithRotation` 叠加 `form.transform.createMatrix()`，并改用相机相对原点保持大坐标精度。
- **替换模式边界「反向归零死区」、零点跳变与多箱重叠**：
  - `GrassWaveWind()` 水平 XZ 平面改用 `atan(crossZ, d)` 角度球面插值（SLERP），消除 `acos` 边界抖动，180° 反向混合时绕弧平滑转向不再归零；接管权重乘 `min(vlen, 1.0)` 平滑退出，多替换风箱重叠按 `occRep > 1.0` 归一化。
  - `GrassWaveApply` / `GrassWaveComb` 梳理权重 `cover` 乘以 `min(hRg, 1.0)`，消除风力过零时的侧风系数硬跳。
- **Complementary 风箱过渡带二次衰减（`prof²`）**：将水平倒伏量移出 `mix` 直接叠加，与竖直分量及 IterationRP 保持一致的一次线性过渡。
- **替换模式两格高植物接缝撕裂**：`GrassWaveWind()` 复用按植物根部 `floor(y - 0.5)` 采样的结果，消除上下段接管比例不一致的问题。
- **负 `spread` 盒壁零风沟槽与壳模式 `occ` 误替换**：填充模式 `spread < 0` 时盒外（`ddRaw >= 0`）严格归零；壳模式 `occ` 与壳层剖面统一，不再误替换空心内部全局风。
- **`RegionRegistry` 停播淡出失效**：风箱方向向量补乘 `fade()`（与 `WaveRegistry` 对齐），暂停/切换胶片时在 250ms 内平滑收风，并补全 `clear()`。
- **IterationRP 树叶摆幅缩水与缺失局部风**：`GetWindSwayDir` 保留 `length(fallbackDir.xz)` 修正 ~29% 斜向缩水并接入垂直风；树叶分支同步接入风球与风箱推力。
- **`FilmWindCollector.PROBES` 实体滞留**：改用 `WeakHashMap` 避免已关闭胶片的 `IEntity` 被长期强引用。
- **`Patcher.unzip()` 嵌套顶层目录兼容**：自动剥离第三方打包光影 zip 外层多余的单层目录。

### Performance（性能优化）
- **`vec4` Uniform 打包**：使用 Iris `Float4VectorCachedUniform` 将风球与风箱数据从 134 个标量压缩至 **38 个** uniform（17 风球 + 21 风箱），大幅降低每帧 CPU 上传与槽位占用。
- **每顶点缓存与按需采样**：
  - `GrassWavePrepareRegion` 每顶点只执行一次 4 风箱累加并复用（IterationRP 从 **7 次降至 1 次**，Complementary 从 **3 次降至 1 次**）。
  - IterationRP 新增 `GrassWavePrepareWind` 缓存全局风三角函数、SLERP 与阵风，减少 2/3 重复计算。
  - Complementary 将风箱采样下沉至 `DoWave_Foliage` / `DoWave_Leaves`，水面与岩浆顶点零开销跳过。
- **无风源早退 & 跳过冗余四元数运算**：`waveCount == 0 && regionCount == 0` 时直接返回；未旋转风箱（`rot.w >= 0.99999`）跳过两次 `cross()` 运算。

---

## [1.1.0] - 2026-12-03

- 新增「风箱」（`WindRegionForm`），支持方盒 / 椭球、填充 / 壳、叠加 / 局部替换、软边、锐度、扩散与随 Form 旋转缩放。
- 修复两格高植物在风箱过渡带断开的问题（根部 Y 采样 `floor(y - 0.5)` + 位移前坐标采样）。
- 统一 `GuideGlState`、重构光影补丁设置页为双列表 + 一键补丁。
