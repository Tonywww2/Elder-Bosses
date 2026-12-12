# 约定之王资源工具

完整迁移过程、已废弃方案、当前约定及全量重建输入缺口见[原作Boss迁移规范](../../docs/migration/source-boss-migration.md)。

## 当前来源

- `mesh/base.geo.json`：仍用于绑定的原项目网格与 UV 输入。
- `rig`：当前源关节、HKX 转换记录、玩家投技与特效解包输入。
- `geo/source_rig_calibration.geo.json`：绑定与腰部蒙皮计算使用的校准骨架。
- `inputs/source_parameter_supplement.json`：补充参数输入。
- `scripts`：当前提取、转换、网格绑定、合同和贴图生成工具。
- `arena`：当前竞技场制作输入和生成工具。
- `audio`：当前原创音源与制作输入。
- `tests/SourceTimelineCheck.java`：现有时间轴与战斗专项检查。

`SourceTimelineCheck --expanded-landings`只检查扩大场地后的锁点路线、远距离接触、下降时机和原命中范围，覆盖狮子斩及相关突进／腾空落地段；不启动游戏。

`SourceTimelineCheck --gravity-lock`只检查3015重力回旋的60%飞行距离锁点、变速时钟、远距离落地及锁点后躲避，不启动游戏。

`SourceTimelineCheck --grab-combo-polish`只检查星陨75%落点偏移及边界余量、投技基础伤害／重复魅惑双倍／当前配置、一次结算时刻，以及投技和连段的同步数值模型取样与身体连续性；不启动游戏。

`SourceTimelineCheck --grab-damage`仅核对每次投技伤害、重复魅惑的完整公式翻倍、秒杀开关、一次结算门限与当前配置注册，不检查模型或启动游戏。默认基础伤害20加攻击力的200%，非秒杀重复投技为该总伤害的2倍。

`SourceTimelineCheck --great-light`只检查米凯拉之光的连续扩张、随机落光、追踪范围与落地锁点、预警与伤害半径、持续命中间隔、扩张进度速率、变速时钟及当前施法存档往返；不启动游戏。

`SourceTimelineCheck --gravity-format`只检查3017和3028的独立原始HKX姿态见证、当前运行资源哈希、真实GeckoLib解析及身体／腰部通道插值、命中骨架映射和既有落地适配；用NeoForge当前类路径运行。Forge验证在`build/GravityFormatCheck.java`中直接复用相同定向方法及辅助函数，避免该综合检查其他分支的NeoForge专属API影响编译；两者均不启动游戏。

`rig/player_grab_source`、`rig/source_map`、`rig/source_sfx_geometry`、
`rig/source_sfx_textures`、`rig/source_shared_sfx`为本地解包原件目录，由Git忽略。
全新检出仍可直接build；重新提取、转换相关资源时需用本地原作输入和对应提取脚本恢复这些目录。

## 唯一运行资源

| 类型 | `src/main/resources/assets/elder_bosses/` 下的位置 |
| --- | --- |
| 模型 | `geo/entity/promised_consort.geo.json` |
| 动画 | `animations/entity/promised_consort/source_*.animation.json` |
| 实体贴图 | `textures/entity/promised_consort/` |
| 特效贴图 | `textures/particle/promised_consort/` |
| 战斗、特效与玩家姿态合同 | `boss/promised_consort/` |
| 挂点与骨架映射 | `boss/promised_consort/rig/` |

80 个姿态支持 81 个 TAE 段和 22 个技能入口。模型的 Master、身体 Root、Pelvis 位移与旋转保留；
实体位移由服务端处理，客户端只移除重复的 Master 平移。腰部采用当前仿射蒙皮控制，双刀使用源装备关节。
详见 [身体移动规则](rig/BODY_MOTION_POLICY.md)、[技能配置](../../docs/config/promised-consort-source-skills.md)和[验收项目](ACCEPTANCE.md)。

## 生成流程

普通配置或时间轴调整无需重新转换动画。按修改范围执行相应脚本：

全量重建`source_contracts`前须恢复`inventory/source_ai_functions.json`或从原AI重新生成可靠索引；当前该输入缺失。现有运行资源的默认build不执行此生成脚本。

```powershell
python tools/consort/scripts/build_source_contracts.py
python tools/consort/scripts/build_runtime_contracts.py
python tools/consort/scripts/build_combat_contracts.py
python tools/consort/scripts/build_fxr_contracts.py
python tools/consort/scripts/build_ground_areas.py
python tools/consort/scripts/build_source_config.py
python tools/shared/config/build_presentation.py
python tools/consort/scripts/validate_assets.py
```

这些脚本直接更新当前运行资源；最后一个脚本核对资源并输出 `build/asset-validation/consort/resources.json`。
`paths.py` 统一输出目录。未发布的参数和原作解包输入保留在工具目录，不混入 JAR。

仅在 HKX、骨架或绑定改变时，依次使用 `convert_source_bank.py`、`bind_model.py`、
`bake_mesh_skin.py`、`settle_recovery.py`；后者将3006、3025最后1.2秒归入源待机姿势，再根据修改后的骨架重算腰部仿射蒙皮。攻击窗口、总时长与Master位移保留，报告位于`rig/recovery_settle.json`。原作目录只读。
原作工具依赖的 Python 库与解包程序使用本地已安装环境；原游戏文件和私人参考视频不发布。

仅重建重力陨石3017及二阶段最终俯冲3028时，用Python 3.13运行`tools/consort/scripts/rebuild_gravity_meteor.py`，`PYTHONPATH`包含`.workspace-tools/python`与`build/python-tools`。该脚本从本地原始HKX读取`maxFramesPerBlock`，按头部`blockDuration/frameDuration`独立解码并核对全部源帧，再重烘焙这两个动作的腰部；不修改配置、几何、源HKX或其他动作。不再生成930017拼接姿态。可复核的原始姿态、压缩参数、错误调用复现及哈希写入`rig/gravity_meteor_conversion.json`。

米凯拉的腰腹、头发、头部及四手由`refine_miquella.py`生成。需要单独调整这些网格时运行
`python tools/consort/scripts/refine_miquella.py`，无需重烘焙动画或腰部蒙皮。
当前长发分内外两层，共16束、62段，沿三条动作链分段，另有4束侧发和3束后颈短发。头部使用统一五官坐标和收窄下颌，
四手保留60个原指节挂点并采用分层掌心和渐细指尖。长发各段在两张图集的 V=388 起独立展开，
局部 X 轴顺着发束，约每模型单位一个纹素。两面反向排布以对齐转折处的高光，排布见 `refine_miquella.py` 的 `lock_uv`。
骨盆至胸部之间补齐三段随脊柱弯曲的腰腹及髋部接片，各段重叠1模型单位，连接上衣和下袍。
`rig/hair_volume.json`记录当前米凯拉网格生成结果。

拉塔恩本体占450个方块，米凯拉及光环占220个。胸甲和披风由`bind_model.py`调用`refine_mesh.py`与`consort_armour.py`生成。新增的狮纹、甲片及红鬃使用本体和幻影两张512×512图集内从第328行（V=328）开始的区域。修改贴图时两张图要保持相同的UV布局。

运行`python tools/consort/scripts/export_blockbench.py`可用正式几何和本体图集重新生成[可编辑工程](blockbench/promised_consort.bbmodel)。导出会覆盖该工程，手工改动应先另存。动作库单独存放，在 Blockbench 中导入对应的`source_*.animation.json`即可查看。

## 预览和报告

骨架核对由 `build_rig_preview.py` 生成，位置为 `build/asset-previews/consort`。
预览输入由转换器按需生成。检查日志、包内清单和临时编译输出属于 `build`，不保留多份历史验收报告。

投技台词复用现有字幕系统，使用`SourceTimelineCheck --grab-dialogue`专项检查分句替换、重复捕获、中断清理、重载取消与字幕开关；该检查用NeoForge 1.21.1的当前类路径编译运行。台词与触发规范见[字幕规范](../../docs/dialogue/boss-voice-lines.md)。

场地边界使用`SourceTimelineCheck --arena-boundary`专项核对当前同步字段、真实逻辑圆、玩家靠近显现、局部弧段及战斗生命周期。可追加输出路径导出未投影的轮廓点、半径和显示距离；当前已移除边界雾及其GPU用例，贴地线使用原版线条程序。
