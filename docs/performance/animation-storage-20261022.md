# 2026-10-22：动画存储压缩与动作对比

## 交付结果

使用默认 `build`，运行时 JAR 已低于十进制 100 MB（100,000,000 字节）。

| 平台 | 优化前 | 优化后 |
| --- | ---: | ---: |
| Forge 1.20.1 | 132,193,864 字节 | **92,470,960 字节** |
| NeoForge 1.21.1 | 本轮未保存独立旧包 | **92,437,022 字节** |

Forge 减少 39,722,904 字节，约 **30.05%**。新包的条目集合与优化前完全相同；内容变化仅为 137 份动画曲线和 `CompactAnimation.class`，其他代码、模型、贴图、音效及资源字节一致。两个平台均核对了实际打包的全部 EBA2 资源与工作区输出。

默认构建新增 `verifyRuntimeJarSize`：最终运行时 JAR 达到或超过 100,000,000 字节即失败。源码 JAR 不受此限制。

## 存储约定

动画编译格式由 EBA1 更新为 EBA2：

- 每个关键帧的时间戳仍为 float64，时长、循环方式、骨骼、通道和全部关键帧保留。
- XYZ 位置、旋转、缩放由 float64 改为 float32。单个时间戳加 XYZ 从 32 字节降为 20 字节。
- 相同完整曲线仍可共享存储；不抽帧、不重采样，也不改动动作、事件或播放速度。
- 读取后仍扩展为原有 double 数组并使用原插值器。本轮优化的是磁盘与下载体积，不宣称减少运行时数组内存。
- 源 JSON 的 137 项 SHA-256 与优化前一致，继续保留在源码中。旧 EBA1 不由当前读取器兼容；手工覆盖曲线的资源包需重新生成 EBA2。

重新生成：

```powershell
python tools/shared/compile_animation_curves.py
.\gradlew.bat build
```

编译器默认将当前报告写入 `artifacts/animation-curves/compilation.json`；本次使用独立的 `artifacts/animation-storage-20261022/curve-compilation.json`。普通构建校验格式及源文件哈希，无需安装 Python。

## 全量数值核对

复用 `CompactAnimationValidation`，以原始 JSON、优化前 JAR 与当前实际读取器比较：

| 项目 | 结果 |
| --- | ---: |
| 资源数 | 137 |
| 完整保留的 XYZ 关键帧 | 5,769,337 |
| 完整保留的通道 | 230,779 |
| 与平台 GeckoLib 对照的轴采样 | 14,539,077 |
| 最大 XYZ 关键帧舍入差 | 0.000005000000101 |
| 优化前后最大位置插值差 | 0.000004999999874 模型单位 |
| 优化前后最大旋转插值差 | 0.00000008454 弧度 |
| 优化前后最大缩放插值差 | 0.000000004999 |
| 抽样动作全部关节 FK 最大差 | 0.0000007278 格 |
| 抽样动作挂点 FK 最大差 | 0.000001722 格 |

每个时间戳逐位相等，每个 XYZ 恰好等于原数值转换为 float32 的结果，过滤骨骼时的跳读也已核对。

首次检查沿用了旧的 Gecko 浮点采样差阈值，位置差出现 0.000244140625 模型单位。见证定位到拉塔恩 3021 的 `frame_001`、Y 轴、4.3750001175 秒：原值 2330.2972444163693，优化后 2330.297240627307，实际变化仅 0.000003789062248；两者位于 float32 舍入分界线两侧，最后转为 float 时相差一个 ULP。报告保留此结果及基线误差；最终门限改为直接约束本次优化造成的插值变化，并独立约束真实 FK 和可见顶点变化，避免把浮点量化台阶当作实际 double 插值位移。

## 随机动画动图

抽样种子：`14168314389948616894`。从每个 Boss 的源战斗动作候选中各随机抽两段，抽样清单及全部作者资源哈希保存在 [selection.json](../../artifacts/animation-storage-20261022/selection.json)。

每段左侧为优化前 float64 JSON，右侧为实际 EBA2 读取器；使用相同时间、镜头、模型、UV、材质及完整骨骼 TRS。20 fps、源动作 1 倍速，包含动作终点。GIF 两侧共用调色板，核对导出帧数与总播放时长。

| Boss / 动作 | 帧数 | 可见顶点最大差，格 | 动图 |
| --- | ---: | ---: | --- |
| 拉塔恩 3016 | 77 | 0.0000001113 | [查看](../../artifacts/animation-storage-20261022/radahn-3016-before-after.gif) |
| 拉塔恩 20010 | 138 | 0.0000004314 | [查看](../../artifacts/animation-storage-20261022/radahn-20010-before-after.gif) |
| 女武神 3002 | 57 | 0.00000004565 | [查看](../../artifacts/animation-storage-20261022/malenia-3002-before-after.gif) |
| 女武神 3038，水鸟乱舞 | 178 | 0.0000002685 | [查看](../../artifacts/animation-storage-20261022/malenia-3038-before-after.gif) |

四段接触表已人工查看，未发现可见动作差异。像素变化占比为 0.00062%–0.00156%，主要处于极小数值变化影响的边缘采样处；并非所有像素逐位相同。

预览由离线 OpenGL 工具渲染，保留身体升降；不展示竞技场中的水平追击路线、战斗特效、米凯拉及程序控制的翼部。这是本次曲线存储对比，不是游戏内战斗或光影兼容验收。本轮未启动游戏，也未改写游戏配置或存档。

复现动图：

```powershell
python tools/shared/memory/render_storage_comparison.py --java-home <本机JDK目录>
```

需要现有 Forge 运行类路径，可使用 `tools/shared/check_classpath.init.gradle` 的 `writeCheckClasspath` 任务生成。随机清单在渲染前固定，不会因为重渲染而重新抽样。

## 证据

- [编译清单](../../artifacts/animation-storage-20261022/curve-compilation.json)
- [Forge 数值核对](../../artifacts/animation-storage-20261022/numeric-validation.json)
- [NeoForge 数值核对](../../artifacts/animation-storage-20261022/numeric-validation-neoforge.json)
- [渲染与顶点差报告](../../artifacts/animation-storage-20261022/render-comparison.json)
- [实际交付包大小、哈希与资源核对](../../artifacts/animation-storage-20261022/release-validation.json)

默认构建日志和优化前基准包位于 `build/animation-storage-20261022`，属于本机验证产物。报告与动图不进入模组 JAR。
