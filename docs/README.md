# 当前项目文档

## 共通系统

- [项目开发规范](../AGENTS.md)
- [原作Boss迁移规范与约定之王实施记录](migration/source-boss-migration.md)
- [原作Boss迁移SKILL](skills/source-boss-migration/SKILL.md)：解包、计划、动作、模型、特效及状态机迁移与优化
- [主配置规范](config/README.md)与[完整示例](config/elder-bosses-common.example.toml)
- [装备饰品效果与配置](accessories.md)
- [大卢恩弯弧与神授](great-runes.md)：特殊饰品槽、激活与NBT上限、背部光环和三种大卢恩效果
- [字幕与非语言音效](dialogue/boss-voice-lines.md)
- [玛莲妮亚原作台词核对与接入](dialogue/malenia-source-dialogue.md)
- [约定之王与米凯拉原作台词核对](dialogue/promised-consort-source-dialogue.md)
- [技能范围指示器](indicators/boss-skill-indicators.md)
- [双 Boss 特效调查与优化设计](art/boss-vfx-audit.md) · [离线技能与事件看板](art/boss-vfx-board.html)
- [着色器性能与优化验证](performance/shaders.md)
- [自定义着色器与光影兼容](rendering/shader-compatibility.md)

## 塔与树 · 双区域关卡设计提案

- [设计总案与场景概念](arenas/legacy-regions/README.md) · [交互图册](arenas/legacy-regions/atlas.html) · [原作地图考据](arenas/legacy-regions/sources.md)
- [城镇与室内布局](arenas/legacy-regions/city.md) · [贝瑞特驻敌](arenas/legacy-regions/tower-encounters.md) · [圣树驻敌](arenas/legacy-regions/tree-encounters.md)

## 约定之王

- [当前战斗规格](bosses/promised-consort-radahn.md)
- [技能配置与原作动作段](config/promised-consort-source-skills.md)
- [当前资源工具](../tools/consort/README.md)与[验收项目](../tools/consort/ACCEPTANCE.md)
- [竞技场合同](arenas/promised-consort-arena.md)
- [美术规范](art/promised-consort-radahn-art-bible.md)
- [参考来源](references/promised-consort-radahn-sources.md)

## 腐败女神

- [原作骨骼、模型、动作与技能迁移记录](migration/malenia-source-migration.md)
- [当前战斗规格](bosses/malenia-blade-of-miquella.md)
- [技能设计](bosses/malenia-skill-design.md)
- [当前原作迁移工具](../tools/malenia-source/README.md)与[几何绑定输入](../tools/malenia/README.md)
- [圣树竞技场](arenas/malenia-arena.md)
- [美术规范](art/malenia-art-bible.md)
- [参考来源](references/malenia-sources.md)

## 融泥骑士

- [战斗、造型、动作、特效与场地设计](bosses/putrescent-knight.md)
- [原作证据、80 个事件段及姿态索引](migration/putrescent-knight-source-map.md)
- [离线战术图 · 人马分袭、灵火、场地、回旋掷刀、逆潮与裂扇](art/putrescent-knight-tactics.html)
- [石棺大洞 · 剖切预览与花园解封](art/stone-coffin-fissure.html) · [寻找入口与祭坛召唤](bosses/putrescent-knight.md#石棺大洞与融泥祭坛) · [奖励与再战](bosses/putrescent-knight.md#奖励与再战)
- [深紫花园 · 立体剖面](art/stone-coffin-fissure.html#garden) · [花园静态预览](art/deep-purple-garden.png) · [深紫蜜花和洞顶光束](bosses/putrescent-knight.md#石棺大洞与深紫花园)
- [追忆合成与战技操作](bosses/putrescent-knight.md#追忆合成与战技操作) · [物品图库](../tools/items/gallery.html)
- [沉铜铸庭 · 试炼场三维预览](art/mounted-arena.html)
- [融泥骑士 · 模型预览](art/putrescent-knight.png) · [Blockbench 工程和动作导出](../tools/mounted/README.md)
- [双阶段战斗配乐与 16 个动作音效试听](../tools/mounted/audition.html)

## 目录规则

保留当前规范与必要的源资料。已完成阶段的计划、版本说明、旧候选和重复验收记录不作为当前规范保存。
运行模型、动画、特效和合同置于 `src/main/resources`；制作工具置于 `tools`；可再生成产物置于 `build`。
项目只使用一个 common 配置；掉落、配方、集合标签和建筑资源按 Minecraft 数据包结构组织。
