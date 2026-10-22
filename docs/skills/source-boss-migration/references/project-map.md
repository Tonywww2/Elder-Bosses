# Elder Bosses当前工具与入口

此表依据2026-10-05的项目整理，用于定位现有工作。执行前核对文件和脚本输入；该技能不自带解包器或原游戏文件，也不复制现有生成工具。以下路径相对仓库根目录。

## 资料与现状

- [迁移历史及缺口](../../../migration/source-boss-migration.md)：查原因与证据，历史数值必须对照后续改动。
- [资源工具](../../../../tools/consort/README.md)：制作依赖、当前输出与按范围生成规则。
- [当前技能规范](../../../config/promised-consort-source-skills.md)、[主配置](../../../config/README.md)、[验收表](../../../../tools/consort/ACCEPTANCE.md)：查当前玩法及验证边界。
- [身体移动规则](../../../../tools/consort/rig/BODY_MOTION_POLICY.md)：根位移和完整局部TRS合同。
- [性能记录](../../../performance/shaders.md)、[GPU工具](../../../../tools/shared/shader_perf/README.md)、[光影夹具](../../../../tools/shared/shader_compat/README.md)：查限定负载与复现方法。

`docs/assets/reference/elden_ring/README.md`包含早期冻结Master／Root和旧路径描述；它可用于定位原归档，不作为当前动作方案。不要复制那些方案。具体旧文档矛盾先记录，再按当前任务范围处理。

约定之王实例为`c5220`；源依赖包括`c9997`、公共AI、地图`m20_01_00_00`与玩家`c0000`。其80个HKX支持81个TAE段与22个入口；这些统计和角色ID只用于定位该实例。

马莲妮娅实例为`c2120`，当前337原骨骼、146个制作区HKX、62个正式TAE段及52个共用姿态。入口为[迁移记录](../../../migration/malenia-source-migration.md)与[制作区](../../../../tools/malenia-source/README.md)；实现为`boss/malenia/source`及现有Controller／Executor。正式模型在`geo/malenia`，动作在`animations/malenia/source`，合同在`boss/malenia`。`tools/malenia`只作为旧几何绑定输入，不能直接覆盖新运行骨架。

## 输入和运行输出

| 内容 | 路径 |
| --- | --- |
| 本地原作binder／展开内容／依赖 | `docs/assets/reference/elden_ring/promised_consort_radahn/` |
| 旧网格与UV制作输入 | `tools/consort/mesh/base.geo.json` |
| 校准骨架、转换和身体报告 | `tools/consort/geo/source_rig_calibration.geo.json`、`tools/consort/rig/` |
| 本地玩家、地图、特效解包输入 | `tools/consort/rig/player_grab_source`、`source_map`、`source_sfx_geometry`、`source_sfx_textures`、`source_shared_sfx` |
| 补充参数／制作常量 | `tools/consort/inputs/source_parameter_supplement.json`、`tools/consort/config/` |
| 正式模型 | `src/main/resources/assets/elder_bosses/geo/entity/promised_consort.geo.json` |
| 正式动作 | `src/main/resources/assets/elder_bosses/animations/entity/promised_consort/source_*.animation.json` |
| 动作／参数／效果／挂点合同 | `src/main/resources/assets/elder_bosses/boss/promised_consort/` |
| 模型／粒子贴图 | `src/main/resources/assets/elder_bosses/textures/entity/promised_consort/`、`src/main/resources/assets/elder_bosses/textures/particle/promised_consort/` |
| 默认配置／展示 | `src/main/resources/assets/elder_bosses/boss/promised_consort/source_config_defaults.json`、`src/main/resources/assets/elder_bosses/config/presentation.json`及同assets根下的`lang/` |
| 数据包 | `src/main/resources/data/`，保持目标版本单／复数目录区别 |
| 可再生成预览与检查日志 | `build/asset-previews/consort/`及对应专项`build`目录 |

原作原件目录部分被Git忽略，新检出可build既有运行资源，但不能据此宣称所有制作输入已齐。当前全量`build_source_contracts.py`需要`tools/consort/inventory/source_ai_functions.json`；该文件在整理时缺失，先从真实AI恢复可靠索引。不要直接运行全量重建覆盖运行资源。

## 按改动范围选择生成工具

这些脚本可能直接覆盖正式资源，先读入口、输入和输出，再执行需要的步骤；不是无条件全量执行清单。

| 范围 | `tools/consort/scripts/`入口与依赖 |
| --- | --- |
| 定向解包／分析 | `decompress_source_zstd.py`只处理已确认ZSTD包装；`inspect_c5220_tae.py`、`inspect_c5220_behavior.py`、`inspect_c5220_motion.py`、`build_c5220_source_analysis.py`分析已解包输入 |
| 地图、抓取与贴图 | `read_source_map.py`、`analyze_player_grab.py`、`export_player_grab_pose.py`、`export_sfx_textures.py`，各自需要对应原输入 |
| 骨架／HKX／绑定改变 | `convert_source_bank.py` → `bind_model.py` → `bake_mesh_skin.py` → `settle_recovery.py`；后者包含本项目定位后的尾段适配 |
| 米凯拉几何单改 | `refine_miquella.py`，无需因此重做全部动作 |
| 演出或局部修复 | `build_phase_transition.py`、`build_combat_pose_repairs.py`，核对最终核心骨架与派生控制 |
| AI／TAE证据合同 | `build_source_contracts.py`，须补齐上述缺失索引 |
| 可消费战斗／特效／地面范围 | `build_runtime_contracts.py`、`build_combat_contracts.py`、`build_fxr_contracts.py`、`build_ground_areas.py`，按真实上游依赖选择 |
| 技能配置 | `build_source_config.py`；展示由`tools/shared/config/build_presentation.py`维护 |
| 骨架预览／资源核对 | `build_rig_preview.py`、`validate_assets.py` |

`paths.py`是正式输出目录的统一定义。普通状态、命中或数值修改不重跑全部HKX。补充参数、FXR节点和当前制作常量有独立输入，不通过改原件伪造新证据。

## 运行代码入口

共享包前缀为`src/main/java/com/tonywww/elder_bosses/`。下表Boss源执行类位于该前缀下的`boss/promisedconsort/source/`，简称`Source...`对应完整类名`PromisedConsortSource....java`，`HolyColumns`对应`PromisedConsortHolyColumns.java`：

| 问题 | 查找入口 |
| --- | --- |
| 正常战斗／遭遇／受伤与目标 | `boss/promisedconsort/PromisedConsortEntity.java`及`boss/promisedconsort/source/PromisedConsortSourceCombat.java`；先确认调用路径，旧CombatController仍有测试／保留用途 |
| 原AI／动作链／事件 | 同Boss的`source/PromisedConsortSourceAi.java`、`SourceController`、`SourceTimeline`、`SourceSession`及`SourceExecutionData`，类名带完整`PromisedConsort`前缀 |
| 姿态与时钟 | 同目录`SourcePlayback`、`SourcePose`、`SourceMotion`、`SourceTimeWarp`、`SourceAttachments` |
| 实际命中／落点／投技 | 同目录`SourceCollision`、`SourceHitVolumes`、`SourceLanding`、`SourceGrounding`、`SourceProjectiles`、`SourceSegmentHits`、`SourceGrab`与`SourceGrabMotion` |
| 范围／音效／特效／转场 | 同目录`SourceIndicators`、`SourceAudio`、`SourceVisuals`、`SourceFfx`、`HolyColumns`与`SourceTransition` |
| 客户端几何／材料／光影 | `client/indicator/ClientIndicatorRenderer.java`、`client/vfx/`、`client/vfx/ClientShaderWorldPass.java`及`mixin/BossShaderWorldPassMixin.java`；着色器位于`src/main/resources/assets/elder_bosses/shaders/core/` |
| 主配置／展示与平台差异 | `platforms/config/`、Boss的`config/`、`platforms/client/`及Stonecutter条件代码 |

## 最少验证与默认交付

复用`tools/consort/tests/SourceTimelineCheck.java`中的对应选项；先读取其入口，选择本次受影响的检查，不运行所有历史模式。所需classpath可由`tools/shared/check_classpath.init.gradle`的`writeCheckClasspath`生成。配置变更复用`tools/shared/config/ConfigPresentationCheck.java`，在独立build目录内核对注册、当前默认及双语。

GPU测量用`tools/shared/shader_perf/run_gpu.ps1`，范围和参数先读工具README；仅改雾时用`-ArenaFogOnly`，需要真实网格时由现有边界检查导出。光影兼容通过`tools/shared/shader_compat.init.gradle`夹具，在隔离目录执行；需要Photon／Complementary时先核对本地测试依赖。夹具不是普通交付构建参数。

有代码或运行资源变更时，默认构建：

```powershell
.\gradlew.bat :1.20.1-forge:build :1.21.1-neoforge:build
```

使用项目可运行Gradle的JDK，目标版本仍由各子项目设置。交付各版本`build/libs`中的本模组JAR；核对变更资源、测试类与嵌入依赖。仅技能文档变更运行frontmatter与链接检查，不构建或启动游戏。
