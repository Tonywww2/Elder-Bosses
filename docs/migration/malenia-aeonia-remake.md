# 猩红艾奥尼亚花朵重制

2026-10-18：按用户要求，从原作解包花朵后重新制作，已接入两阶段共用的开花表现。

## 原作证据

- 角色包：`c2120.chrbnd`，模型 `c2120.flver`。
- 实际花朵是模型中第28号网格，材质为 `c2120_Arts_Petal`。主面集含2720个顶点、3520个三角形。
- 花朵由32片花瓣组成，每片85个顶点；每片有6节 `Xtra_Petal_###_##` 蒙皮骨骼，共192根。
- 对应贴图来自 `c2120_h.tpf` 与 `c2120_l.tpf`：`c2120_Arts_Petal_a`、`c2120_Arts_Petal_em` 及低分辨率版本。高分辨率贴图为256×2048的BC1 sRGB。
- 开合姿态来自完整转换的 `a000_003019.hkx`。读取5.1～8.5秒的原花瓣骨骼姿态，核对收拢、向外翻卷、长尖端卷曲的变化。
- TAE 3019与20002均在25～105帧使用621290、105～150帧使用621291、150～153帧使用621292。这里帧率为30；这些粒子事件用于确认动作关联，花瓣几何本身来自角色FLVER。

原作参考只保存在本地 `docs/assets/reference/elden_ring/malenia/aeonia/`，该目录已被项目忽略规则排除。文件包括：

| 文件 | 内容 |
| --- | --- |
| `source_flower.json` | 原顶点、三角形、UV、权重、骨骼、源文件与贴图哈希 |
| `source_bind.obj` | 保留原拓扑的绑定姿态 |
| `source_open_8_5s.obj` | 原动画8.5秒的完整蒙皮姿态 |
| `aeonia_source.mtl`、`c2120_Arts_Petal_a_h.png` | OBJ检查用材质与原贴图解码 |
| `source-opening.png` | `--inspect`生成的原姿态序列，可用于检查开合方向 |

DDS解码只在内存中将BC1 sRGB的格式标识映射到Pillow支持的BC1标识，原DDS内容不修改。

## MC重制

保留原32片花瓣的独立方向、宽度变化和开合关系；每片重新划分为9个横截面，截面有左右边与中央折线，形成16个四边形。尖端保留较短的折段，主体使用较宽的平面。

| 项目 | 当前值 |
| --- | --- |
| 花瓣 | 32片 |
| 几何 | 864个共享顶点、512个四边形 |
| 每次渲染提交 | 2048个顶点；此前为2688个，减少约23.8% |
| 开合 | 9个预烘焙姿态，运行时只插值坐标 |
| 开花时长 | 沿用14 tick，将原5.1～8.5秒重新定时 |
| 材质 | 重新制作的32×128像素图，连续主脉、分支脉纹、成片杂色与离散色阶 |

以下为MC适配，不是原作参数：

- 花心以服务端落点为地面基准。原网格低于根部的花瓣折面做平滑压缩，避免为了抬高最低花尖而把整个花心抬离地面。插值后再次扣除最低点误差。
- 保持原作Y轴方向，取消旧花朵的整体上下翻转。
- 完全展开的最大水平半径归一化为1，继续使用现有显示半径 `伤害区域半径 × 1.32`。
- 完全展开后保持末姿，并使用现有生命周期最后16 tick的淡出；不播放原作后续萎落与角色起身造成的花瓣移动。
- 使用双面折面和量化明暗，不在运行时蒙皮，也不重复绘制上下两层及侧壁。

伤害区域、开花触发、落点与技能时间仍由既有服务端逻辑控制。花朵在既有光影兼容的世界特效通道中绘制，使用独立带贴图批次；同一着色器的刀光与地面效果保留其原模式。

## 正式资源与制作入口

- 制作脚本：`tools/malenia-source/scripts/extract_aeonia.ps1`、`remake_aeonia.py`。
- 可编辑工程：`tools/malenia-source/blockbench/malenia_aeonia.bbmodel`，通用网格格式，32个花瓣网格与内嵌贴图。它是独立世界特效工程，不应合并进角色骨架。
- 来源与重制清单：`tools/malenia-source/rig/aeonia_remake.json`。
- 正式几何与开合：`assets/elder_bosses/models/effect/malenia_aeonia.json`。
- 正式贴图：`assets/elder_bosses/textures/effect/malenia_aeonia_petal.png`。
- 绘制：`ClientMaleniaAeonia`、`MaleniaAeoniaModel`、`MaleniaEffectShader.PETALS`。

重生成顺序：

```powershell
powershell -ExecutionPolicy Bypass -File tools/malenia-source/scripts/extract_aeonia.ps1
python tools/malenia-source/scripts/remake_aeonia.py
# 仅在需要检查原姿态时运行：
python tools/malenia-source/scripts/remake_aeonia.py --inspect
```

重制脚本需要NumPy、SciPy和Pillow，以及现有原作骨架映射、完整转换动作和FLVER提取结果。它会覆盖本次花朵的生成资源；手工修改先回写脚本或单独保存工程。

## 本次验证

- Blockbench MCP成功导入：32个网格、512个面、32×128内嵌贴图；已核对实际模型截图。
- `tools/malenia/tests/SkillVisualCheck --aeonia`使用正式几何、材质和着色器，核对收拢／展开以及正面、俯视、反面六个视图；检查中间开合姿态贴地、显示半径、生命周期与淡出。
- 预览：`build/malenia-source/aeonia-checks/preview/aeonia-remake.png` 与 `aeonia-blockbench.png`。
- Forge与NeoForge默认build通过；最终JAR中的几何及贴图与正式资源逐字节一致。构建日志：`build/aeonia-remake-final-build.log`。
- 未启动游戏；游戏内战斗观感与光影包效果仍需手动验收。

## 2026-10-18：实机崩溃与落点修复

报告 `run/crash-reports/crash-2026-10-18_15.17.15-client.txt` 指向 `MaleniaAeoniaModel$Holder`：`Class.getResourceAsStream` 在游戏的模块加载环境中返回空，静态初始化异常随后中断渲染。当前改为通过客户端资源重载监听器与 `ResourceProvider` 加载，渲染阶段只读取已解析模型。初次缺失时安全跳过花瓣；热重载失败时保留上次有效模型；下次成功重载可恢复，不再触发不可恢复的类初始化失败。

开花在动作开始时完成一次地面锁点。指示器只在锁点就绪后显示，俯冲、落地爆炸及持续花朵共用该点；已移除落地后用本体坐标改写落点的事件。原作水平位移在抵达该点后停止推进；玩家离开、升降或本体后续姿态变化都不会拖动预警区域。两阶段开花使用同一约束。

针对检查：`SourceMigrationCheck --aeonia` 通过726项，包含玩家和本体持续移动时的所有预警／落地快照；`SkillVisualCheck --aeonia` 通过资源提供器加载、首次资源缺失、恢复加载、失败重载保留旧模型与实际渲染。检查日志中人为注入的两次 `FileNotFoundException` 属于预期用例。未启动游戏。
