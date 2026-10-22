# 腐败女神：几何绑定输入与场地资源

自2026-10-06起，正式骨架、动作和技能由[原作迁移制作区](../malenia-source/README.md)管理。本目录的`malenia.bbmodel`和`malenia_phase_two.bbmodel`保留为旧网格／图集的编辑输入；其92根骨骼、40段手工动作不是当前正式动作库。

`geo`与`textures`用于拟合新骨架。`current_assets.json`标记为`binding_input_only`；旧几何和手工动作没有正式运行目标，贴图仍使用当前图集。修改网格后导出到本目录，再按新制作区说明重新绑定、烘焙和接入。

旧`export_assets.js`已禁止将输入模型直接覆盖正式模型。`sync_animations.js`仅维护输入工程的旧编辑器动作；当前验证入口`scripts/validate_assets.js`指向新的正式资源合同。旧手工动作的定向检查保留作输入工具参考，不能用于声称新动作已经通过游戏验收。

`arena`仍为当前圣树竞技场结构生成工具与原始输入；音频、美术输入和贴图保持可编辑。当前资源哈希、迁移边界及验收状态见[迁移记录](../../docs/migration/malenia-source-migration.md)。可再生成的预览与日志放在`build`。
