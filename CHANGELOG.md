# Changelog

All notable changes to **GrassWave（风吹草动 / WindStir）** are documented in this file.

---

## [1.1.2] - 2026-12-15

> **⚠️ 升级提示**：补丁版本升级至 **`v43`**（uniform 改用 `vec4` 打包并新增二阶阻尼行进阵风波浪），请在游戏内 BBS 设置 → `风球 / 风箱（GrassWave）` → 点击 **「一键补丁」** 重新生成 `*_GrassWave` 光影副本并重载光影。阵风幅度默认均为 **`0.0`（关闭）**，完全向下兼容 `v1.1.1` 工程与关键帧。

### Added（新增）
- **二阶欠阻尼弹簧行进阵风波浪（草浪 / 麦浪）**：
  - **极简 2 参数设计（幅度 + 频率）**：
    - **全局风**新增 2 条可打关键帧光影曲线：`WIND_GUST`（幅度，默认 `0.0` = 关闭，范围 `0 ~ 2`）、`WIND_GUST_FREQ`（频率，默认 `1.0`，范围 `0.1 ~ 5.0`）。
    - **风箱（`WindRegionForm`）**新增 `gust`（幅度，默认 `0.0` = 关闭，范围 `0 ~ 2`）、`gustFreq`（频率，默认 `1.0`，范围 `0.1 ~ 5.0`），锚定风箱相对坐标沿箱内风向推进波浪（风箱保持线性推力不限幅）。
  - **真实阻尼震荡物理**：采用二阶欠阻尼弹簧阻尼系统（$\omega_n=2.4, \zeta=0.22$）对平滑阵风脉冲的 4 阶稳态谐波响应，主波平滑推倒后带惯性回弹越过基线、经阻尼震荡衰减归位，全程 $C^\infty$ 连续无硬截断，彻底消除高频抖动与归零硬切感。

### Performance & Numerical Stability（性能与数值优化）
- **`vec4` Uniform 打包**：使用 Iris `Float4VectorCachedUniform` 将风球与风箱数据从 134 个标量压缩至 **38 个** uniform（17 风球 + 21 风箱），显著降低每帧 CPU 上传与槽位占用。
- **IterationRP 每顶点缓存全局风（`GrassWavePrepareWind`）**：草与树叶分支每顶点只计算一次三角函数、SLERP 与阵风，减少 2/3 重复计算。
- **Complementary 风箱采样下沉**：将 `GrassWavePrepareRegion` 从 `DoWave()` 入口下沉至 `DoWave_Foliage` / `DoWave_Leaves`，水面与岩浆顶点零开销跳过。
- **数值鲁棒性**：替换模式 SLERP 改用 `atan(crossZ, d)` 消除 `acos` 边界抖动；多替换风箱重叠按 `occRep > 1.0` 归一化；`FilmWindCollector` 出屏兜底改用相机相对原点保持大坐标精度。

---

## [1.1.1] - 2026-12-15

> **⚠️ 升级必读（破坏性变更 & 重打补丁）**
> 1. **补丁版本升级至 `v41`**：本次更新大幅重构了着色器风向算法与每顶点性能，**必须**在游戏内 BBS 设置 → `风球 / 风箱（GrassWave）` → 点击 **「一键补丁」** 重新生成 `*_GrassWave` 光影副本，并在光影菜单中重新加载（插件配置面板现在会自动检测旧版副本并置顶标红提醒）。
> 2. **风向参数改为极坐标（不兼容旧版关键帧）**：
>    - 全局风向曲线由 `WIND_DIR_X / WIND_DIR_Y / WIND_DIR_Z` 更换为 **`WIND_YAW`（水平角） / `WIND_PITCH`（垂直倾角） / `WIND_STRENGTH`（强度，`-10.0 ~ 10.0`）**。
>    - 风箱 `WindRegionForm` 参数由 `dirX / dirY / dirZ` 更换为 **`windYaw` / `windPitch` / `windStrength`**（避开 BBS 实体原生 `yaw / pitch` 轨道），并新增 **`localDir`（随箱旋转 / 局部风向）** 开关（默认开启）。
>    - 旧版工程中的全局风曲线和风箱风向关键帧需按新参数重新设置。

### Added（新增）
- **极坐标平滑风向系统**：方向与强度彻底解耦，在时间轴上对 `WIND_YAW` 或风箱 `windYaw` 打关键帧反向旋转（如 `0° → 180°`）时，风向沿圆弧顺滑过渡，**不再先降到 0（停风）再反向起风**；`WIND_STRENGTH` / `windStrength` 同时支持正负双向值（`-10.0 ~ 10.0`）。
- **风箱「随箱旋转 / 局部风向」（`localDir`）**：开启后风向绑定在风箱局部坐标系，直接给 Form 的 `变换 → 旋转` 打关键帧即可带动箱体与风向同步丝滑转向。
- **补丁版本不匹配醒目提醒**：配置面板自动扫描 `shaderpacks/` 下所有版本与 `v41` 不一致的 `*_GrassWave` 副本，在面板顶部与状态栏标红提示重新打补丁。
- **Fabric Mod 图标**：基于 README 顶部横幅扩方制作 512×512 高清图标 `assets/grasswave/icon.png` 并写入 `fabric.mod.json`。
- **共享补丁生成工具**：新增 `tools/gen_patches.py` 统一维护 Complementary 与 IterationRP 的共享 GLSL 核心。

### Fixed（修复）
- **【核心】风箱旋转方向相反 & 开关线框导致受力区跳变**：修复 `FormWorldCache.toModel()` 调用 JOML 无参 `Quaternionf.conjugate()` 原地篡改缓存四元数的 Bug，改为只读的 `transformInverse()`。
- **负缩放（镜像）与父级切变破坏四元数**：`FormWorldCache` 分解 3×3 基底时执行 Gram-Schmidt 正交化，并对 `det < 0` 的反射矩阵翻正一轴恢复合法右手系 `SO(3)`。
- **编辑预览串读世界缓存 & 多 Actor 互相覆盖**：`FormWorldCache` 改为 `(entity, form)` 双层索引；编辑预览态不再读取世界缓存。
- **出屏超过 500ms 丢失风箱旋转与平移**：`FilmWindCollector` 兜底路径改用 BBS `FilmMatrices.getMatrixForRenderWithRotation` 叠加 `form.transform.createMatrix()`。
- **替换模式边界「反向归零死区」与零点硬跳变**：
  - `GrassWaveWind()` 水平 XZ 平面改用角度球面插值（SLERP），180° 反向混合时绕弧平滑转向、不再在边界抵消为 `0`；接管权重乘 `min(vlen, 1.0)` 平滑退出。
  - `GrassWaveApply` / `GrassWaveComb` 梳理权重 `cover` 乘以 `min(hRg, 1.0)`，消除风力过零时的侧风系数硬跳。
- **Complementary 风箱过渡带二次衰减（`prof²`）**：将水平倒伏量移出 `mix` 直接叠加，与竖直分量及 IterationRP 保持一致的一次线性过渡。
- **替换模式两格高植物接缝撕裂**：`GrassWaveWind()` 复用按植物根部 `floor(y - 0.5)` 采样的结果，消除上下段接管比例不一致的问题。
- **负 `spread` 盒壁零风沟槽与壳模式 `occ` 误替换**：填充模式 `spread < 0` 时盒外（`ddRaw >= 0`）严格归零；壳模式 `occ` 与壳层剖面统一，不再误替换空心内部全局风。
- **`RegionRegistry` 停播淡出失效**：`getDX / getDY / getDZ` 补乘 `fade()`（与 `WaveRegistry.getS` 对齐），暂停/切换胶片时在 250ms 内平滑收风，并补全 `clear()`。
- **IterationRP 树叶摆幅缩水与缺失局部风**：`GetWindSwayDir` 保留 `length(fallbackDir.xz)` 修正 ~29% 斜向缩水并接入垂直风；树叶分支同步接入风球与风箱推力。
- **`FilmWindCollector.PROBES` 实体滞留**：改用 `WeakHashMap` 避免已关闭胶片的 `IEntity` 被长期强引用。
- **`Patcher.unzip()` 嵌套顶层目录兼容**：自动剥离第三方打包光影 zip 外层多余的单层目录。

### Performance（性能优化）
- **单顶点风箱采样缓存（`GrassWavePrepareRegion`）**：每枚植被顶点只执行一次 4 风箱累加并复用结果（IterationRP 每顶点从 **7 次降至 1 次**，Complementary 从 **3 次降至 1 次**）。
- **无风源早退**：`GrassWaveApply` / `GrassWavePush` 在 `waveCount == 0 && regionCount == 0` 时直接返回。
- **未旋转风箱跳过四元数叉乘**：`rot.w >= 0.99999` 时跳过两次 `cross()` 运算。

---

## [1.1.0] - 2026-12-03

- 新增「风箱」（`WindRegionForm`），支持方盒 / 椭球、填充 / 壳、叠加 / 局部替换、软边、锐度、扩散与随 Form 旋转缩放。
- 修复两格高植物在风箱过渡带断开的问题（根部 Y 采样 `floor(y - 0.5)` + 位移前坐标采样）。
- 统一 `GuideGlState`、重构光影补丁设置页为双列表 + 一键补丁。
