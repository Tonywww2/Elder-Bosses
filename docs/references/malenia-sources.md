# 女武神马莲尼亚：资料与图片台账

> 最后核对：2026-10-07（本轮仅外观）
> 目的：区分原作事实、社区数据、已修复 Bug 与本项目原创改编，并记录本地研究图版权状态。

## 2026-10-07 用户提供的裙摆结构参考

用户附件`codex-clipboard-1617d95b-465f-49ce-a300-6393bd6f32f5.png`展示了腰带下的斜向短叠裙、金色饰边、深色长裙底层与独立垂链，以及腿部露出的开口。本轮依据这些可见层次重做裙摆。图片为雕塑展示，不作为原作精确骨骼或布料物理证据；在MC中按腿部分段跟随现有动作。原图仅保存在本地忽略目录`build/malenia-source/hand-skirt-review/user-skirt-reference.png`供比对，没有进入运行资源。

## 2026-10-06 原骨架外观重做

本轮实际查看以下图片，并与现有模型、原骨架和动作预览对照。采用信息仅涉及造型与材质；手办与雕塑不能提供精确原作骨骼参数。

| 来源 | 实际观察 | 制作采用 |
| --- | --- | --- |
| [Tamashii Nations 官方马莲妮娅商品页](https://tamashiiweb.com/item/15197/?wovn=en) | 翼盔羽片、盔檐遮眼、细分右义臂、灰褐长裙与链纹边饰、左肩暗红披风、毛领与窄长刀 | 重做盔壳和羽片、减薄义臂、以布料长裙替代大块胸板、重排披风折面 |
| [二阶段雕塑作者作品页](https://bruceyee.artstation.com/projects/1x24lo) | 铜红发束与苍白腐败肌肤、旧金义臂、碎片化的大型翼形 | 重做二阶段头发、面部及身体像素材质；保留当前程序翅膀，不从雕塑推导骨骼或技能 |

公开图片只作视觉观察，没有作为模型贴图或图集像素输入。新几何与512×512像素图集通过制作脚本和Blockbench MCP生成，保留现有337根原骨骼及76个蒙皮控制。当前工程与范围见[美术规范](../art/malenia-art-bible.md)和[制作区说明](../../tools/malenia-source/README.md)。

## 2026-09-26 技能视频复核

本轮加入用户提供的 [BV1mT4y1Y7RG](https://www.bilibili.com/video/BV1mT4y1Y7RG/)，并重新抽样 [BV13e4y127eg](https://www.bilibili.com/video/BV13e4y127eg/) 的剑术、水鸟和幻影片段。实际取得匿名低清流，检查了 353 张抽样图；没有按视频标题声称分析 4K60，也未分析原声。

时间位置、样本覆盖、播放流截断限制以及代码核查详见[本轮视频分析](malenia-skill-video-analysis.md)。该记录补充并限制下文的早期说法：水鸟四次独立锁点仍是当前项目合同，未由本轮画面确认其全部原作追踪规则；幻影五次释放为项目适配，六个可见攻击拍属于待复核的还原候选，不能直接等同于六个不同幻影。

对应[技能设计 R1](../bosses/malenia-skill-design.md)明确区分既有实现与拟议修改；研究画面仅保存在忽略的 `build/` 目录，未进入运行资产。

## 2026-09-26 外貌复核

| 官方来源 | 用于当前模型的观察 | 改编边界 |
| --- | --- | --- |
| [Bandai Namco S.H.Figuarts Malenia 商品页](https://store.bandainamcoent.com/merchandise/elden-ring/elden-ring/elden-ring-malenia-blade-of-miquella-shfiguarts?sku=WS91306) | 商品图从多个角度展示翼盔、赤发、贴身旧金甲、右臂义肢、长刀与暗红披风的层次 | 用于轮廓、比例和材质关系；不复制手办纹样或图片像素 |
| [Bandai Namco Europe 马莲尼亚头盔复刻品页](https://store.bandainamcoent.eu/elden-ring-helmet-of-malenia-mini-replica/?setCurrencyId=2) | 官方描述强调翼形盔饰及带雕刻、轻微磨损感的金属表面 | 用方块轮廓和原创低分辨率纹理表达，不照搬头盔细纹 |

V10 外观改动集中在头盔不对称外展、左侧披风折面、暗旧金胸甲和二阶段带孔的深色腐败翼膜。腐败翼的具体块面与像素排布为本项目原创设计；这两件商品不作为二阶段翼形的直接证据。

## 1. 证据分级

| 等级 | 定义 | 使用方式 |
| --- | --- | --- |
| A | Bandai Namco / FromSoftware 官方页面和补丁说明 | 确认官方世界观、版本修复和宣传视觉 |
| B | 游戏内物品描述、可重复观察的战斗行为、社区 Wiki 数据页 | 确认阶段、技能结构、数值与造型；编码前仍需实机复核 |
| C | 攻略命名、规避路线和主观战术 | 仅作设计启发，不当作精确原作参数 |
| D | 本项目原创改编 | Minecraft 生命、伤害、tick、范围、回血上限、腐败系统和原创台词 |

## 2. 核心事实来源

| 来源 | 等级 | 采用信息 | 限制 |
| --- | --- | --- | --- |
| [Malenia, Blade of Miquella - wiki.gg](https://eldenring.wiki.gg/wiki/Malenia,_Blade_of_Miquella) | B | 第一阶段 18,473 HP、第二阶段 14,778 HP；防御 125、韧性 80；三次弹反；命中格挡也回血；环境段称竞技场为带中央浅水的 `wide cavern`，且没有障碍 | 社区维护；未提供竞技场绝对尺寸，不能从文字直接换算格数 |
| [ELDEN RING 官方页](https://en.bandainamcoent.eu/elden-ring/elden-ring) | A | 破碎战争、半神与交界地的官方背景；官方宣传视觉入口 | 不提供马莲尼亚精确战斗参数 |
| [Update 1.04.1 官方来源链接](https://en.bandainamcoent.eu/elden-ring/news/elden-ring-update-notes-104) | A | 2022-04-26 修复马莲尼亚在联机环境中生命恢复不正确的问题 | 官方页面当前可能因地区或站点改版无法正常抽取；措辞由版本页转录交叉核对 |
| [Version 1.04.1 转录](https://eldenring.wiki.gg/wiki/Game_Version/1.04.1) | B | 官方修复措辞及 App 1.04.1 / Regulation 1.04.2 | 用于保留可检索文本，不将 Bug 表现纳入设计 |
| [Patch 1.04 官方说明](https://en.bandainamcoent.eu/elden-ring/news/elden-ring-patch-notes-104) | A | 玩家版猩红艾奥尼亚提高施法速度、降低后摇并增强施法承伤能力 | 玩家法术调整不等于 Boss 数值 |
| [腐败女神的追忆](https://eldenring.wiki.gg/wiki/Remembrance_of_the_Rot_Goddess) | B | 马莲尼亚与米凯拉同为单一神祇的子嗣与神人；分别受腐败和永恒幼年诅咒 | 游戏内物品叙事转录 |
| [玛莲妮亚的义手刀](https://eldenring.wiki.gg/wiki/Hand_of_Malenia) | B | 奉献后不受腐败的义手刀、战争义肢、不败意志之翼 | 玩家武器数值不直接套用 Boss |
| [Waterfowl Dance](https://eldenring.wiki.gg/wiki/Unique_Skill:_Waterfowl_Dance) | B | 玩家武器版为三组输入、十次斩击与末段风压；单足跃步和环形剑风 | 只用于辨析玩家战技，不把其帧数、段数或末段风压移植给 Boss |
| [Scarlet Aeonia](https://eldenring.wiki.gg/wiki/Scarlet_Aeonia) | B | 俯冲、爆发、持续花域；每次开花推进腐败，第三次成为真正女神 | 本项目不据此添加隐藏第三阶段 |
| [Malenia's Great Rune](https://eldenring.wiki.gg/wiki/Malenia%27s_Great_Rune) | B | 抗争意志、受创后反击恢复生命的叙事主题 | 大卢恩玩家效果与 Boss 命中回血不是同一公式 |
| [Malenia's Winged Helm](https://eldenring.wiki.gg/wiki/Malenia%27s_Winged_Helm) | B | 无垢金翼盔、等待米凯拉、对兄长智慧与神性魅力的信念 | 用于造型和人物动机 |
| [Malenia's Armor](https://eldenring.wiki.gg/wiki/Malenia%27s_Armor) | B | 无垢金甲胄及同一叙事 | 不复制原作纹理或甲纹 |
| [Blue Dancer Charm](https://eldenring.wiki.gg/wiki/Blue_Dancer_Charm) | B | 蓝衣妖精授予盲眼剑士流水之剑，剑士封印腐败外神 | 传说叙事，不将妖精实体加入本战斗 |
| [Prosthesis-Wearer Heirloom](https://eldenring.wiki.gg/wiki/Prosthesis-Wearer_Heirloom) | B | 年幼马莲尼亚遇到导师与流水之刃，获得无双力量之翼 | 支撑轻盈剑术而非重甲动作方向 |
| [Valkyrie's Prosthesis](https://eldenring.wiki.gg/wiki/Valkyrie%27s_Prosthesis) | B | 黄金义肢工艺精密，训练后可如真手般运用 | 支撑义肢关节与刀架美术设计 |
| [Miquella's Haligtree](https://eldenring.wiki.gg/wiki/Miquella%27s_Haligtree) | B | 圣树位于交界地北方，分为上层树冠聚落和下层艾布雷菲尔；马莲尼亚位于圣树躯壳脚部深处 | 只用于区域层级和场地语汇，不把地图比例换算为竞技场尺寸 |
| [Elphael, Brace of the Haligtree](https://eldenring.wiki.gg/wiki/Elphael,_Brace_of_the_Haligtree) | B | 艾布雷菲尔沿圣树东北侧分层建造，深处通向受腐败侵染的圣树内部；赐福顺序连接圣树根部与 Boss 战后区域 | 区域页内容简略，具体房间几何以截图观察为主 |

## 3. 关键辨析

| 容易误读的说法 | 核对结果 | 本文处理 |
| --- | --- | --- |
| `125 / 80` 是两阶段韧性 | 原始 Boss 模板字段是防御 125、韧性 80，两阶段相同 | 只保留为原作事实；Minecraft 实现改用实际生命损失按比例累计的硬直值 |
| 第二阶段是同一血条半血转阶段 | 第一阶段归零才转换；第二阶段独立生命约为第一阶段 80% | 实现两条生命池，第二阶段从自身上限 80% 开始 |
| Boss 水鸟等同玩家武器战技 | Boss 页描述四次分别追踪玩家的斩击爆发；玩家战技页则是三组输入、十次斩击加末段风压 | Minecraft 版按 Boss 的四次追踪爆发建模；具体 tick、位移和命中上限仍是改编参数 |
| 联机中马莲尼亚会隔空回血 | 1.04.1 明确修复联机环境回血不正确 | 只有服务端确认接触或格挡时恢复，延迟包不能凭空回血 |
| 她应免疫猩红腐败 | 原作数据是极高抗性而非免疫 | 默认积累倍率 0.10，可由配置改为完全免疫 |
| 第二阶段所有剑击都有额外腐败伤害 | 原作描述为许多攻击施加腐败状态 | 只增加积累，不暗加未列出的生命伤害 |
| 开花三次意味着本战必有第三阶段 | 物品叙事称第三次会成为真正女神，但原作 Boss 战只有两阶段 | 不添加隐藏阶段；留作后续独立 Boss 或剧情钩子 |

## 4. 本地图片台账

`01`-`06` 为 640 像素研究预览，新增竞技场资料 `07`-`10` 为 1280 像素预览。文件页模板只用于记录来源状态，不表示模组获得再分发授权；所有图片统一按受版权保护素材处理。

| 本地文件 | 研究用途 | 来源文件页 | 原图信息 / 许可 |
| --- | --- | --- | --- |
| `01-official-character.jpg` | 翼盔、肩甲、腐败手部、红发和毛领近景 | [Elden Ring Screenshot 07.jpg](https://eldenring.wiki.gg/wiki/File:Elden_Ring_Screenshot_07.jpg) | 3840×2160；官方宣传截图；无自由许可声明 |
| `02-phase-one.png` | 第一阶段动作剪影、长刀比例和根系竞技场 | [ER Malenia Phase 1.png](https://eldenring.wiki.gg/wiki/File:ER_Malenia_Phase_1.png) | 1920×1080；文件页标记 Fairuse |
| `03-phase-two.png` | 第二阶段身体、赤发、义臂和翼根关系 | [ER Malenia Phase 2.png](https://eldenring.wiki.gg/wiki/File:ER_Malenia_Phase_2.png) | 1920×1080；文件页标记 Fairuse |
| `04-concept-art.jpg` | 全身甲胄、披风、义肢刀架和刀身比例 | [Malenia Concept Art.jpg](https://eldenring.wiki.gg/wiki/File:Malenia_Concept_Art.jpg) | 1932×1653；Artwork 分类；无自由许可声明 |
| `05-cutscene-armor.jpg` | 入场座椅、后背层次、圣树根和金叶 | [Eldenringmaleniacutscene1.jpg](https://eldenring.wiki.gg/wiki/File:Eldenringmaleniacutscene1.jpg) | 1920×1080；文件页标记 Fairuse |
| `06-cutscene-bloom.jpg` | 腐败之翼全展、孔洞、菌丝和中央负形 | [Eldenringmaleniacutscene4.jpg](https://eldenring.wiki.gg/wiki/File:Eldenringmaleniacutscene4.jpg) | 1920×1080；文件页标记 Fairuse |
| `07-arena-cutscene-wide.jpg` | 场边根瘤、浅水、湿地表与枯叶密度 | [Eldenringmaleniacutscene2.jpg](https://eldenring.wiki.gg/wiki/File:Eldenringmaleniacutscene2.jpg) | 1920×1080；文件页描述为过场截图并标记 Fairuse；本地 1280×720 |
| `08-haligtree-roots-grace.png` | Boss 前厅石拱、柱列、垂根、盘根与低位暖光 | [ER Site of Grace Haligtree Roots.png](https://eldenring.wiki.gg/wiki/File:ER_Site_of_Grace_Haligtree_Roots.png) | 1920×1080 游戏截图；文件页未声明自由许可；本地 1280×720 |
| `09-malenia-arena-grace.png` | 战后全场、根壁高度、深色凹口、浅水范围和花芯位置 | [ER Site of Grace Malenia, Goddess of Rot.png](https://eldenring.wiki.gg/wiki/File:ER_Site_of_Grace_Malenia,_Goddess_of_Rot.png) | 1920×1080 游戏截图；文件页未声明自由许可；本地 1280×720 |
| `10-haligtree-map.jpg` | 圣树树冠、艾布雷菲尔与根部路径的宏观层级 | [ER Legacy Dungeon Map Miquella's Haligtree.jpg](https://eldenring.wiki.gg/wiki/File:ER_Legacy_Dungeon_Map_Miquella%27s_Haligtree.jpg) | 3500×3500 地图图像；文件页标记 Fairuse；本地 1280×1280 |

缩略图通过 wiki.gg MediaWiki API 的 `imageinfo` 获取；新增素材核对日期为 2026-09-06。文件页链接作为长期来源记录，不依赖可能变化的媒体缓存参数。

## 5. 版权与发布边界

- 《ELDEN RING》、马莲尼亚及相关美术和截图版权归原权利人所有，本项目不声称拥有这些内容。
- wiki.gg 页面正文通常以 CC BY-SA 4.0 提供，但 Fairuse 文件、官方截图和概念图不因此成为自由素材。
- `docs/assets/reference/` 仅用于内部研究，必须从 Gradle `processResources`、发布 JAR、资源包、Modrinth/CurseForge 页面和宣传图中排除。
- 正式模型、纹理、动画、粒子、声音、UI 和竞技场结构必须原创或具有明确可再分发许可，并建立独立资产授权清单。
- 2026-10-18按用户要求，Boss台词改用从本地游戏文本包核对的正式版中英字幕，来源编号与使用范围记录在[台词核对](../dialogue/malenia-source-dialogue.md)。本次未接入对白录音；非语言音效沿用项目素材。
- 若发布版本继续直接使用马莲尼亚、米凯拉、猩红艾奥尼亚等受保护名称与角色形象，项目所有者需自行评估发布平台规则和权利风险。

## 6. 2026-09-07 动作核验结果

- Boss 版水鸟乱舞是腾空停滞后连续四次斩击爆发，每次爆发都会追向玩家；玩家武器战技的三组输入、十斩与末段风压不是 Boss 版逐帧依据。
- 快速斩击的动作骨架是收刀、三次快速斩击、短暂停顿、第四斩。
- 上挑动作随后接一次下劈；飞斩是空中横扫后接突刺。
- 猩红艾奥尼亚的顺序是悬空、向玩家俯冲、落点生成巨花、花朵绽放并释放持续腐败云；第二阶段固定以此招开场。
- 腐败下刺是跃空落刺并在前方产生腐败爆炸；腐败幻影结束后由本体向玩家俯冲。
- 两阶段成功攻击都会恢复生命，盾牌格挡不会阻止恢复；官方 1.04.1 只确认修复联机环境恢复异常，不把旧 Bug 行为纳入设计。
- 原作只确认第二阶段“许多常规攻击”施加腐败，未公开逐招白名单；现有普通/重击/水鸟积累值属于 D 级 Minecraft 适配。
- 原作只确认多个幻影混合斩击与突刺、随后本体俯冲；默认五个幻影、8 tick 间隔、前三斩击/后两突刺及具体空间顺序属于 D 级 Minecraft 适配，不宣称原作精确顺序。
- 水鸟沿实际移动轨迹使用默认宽 3.5 格胶囊、幻影沿生成点至锁定目标点使用默认宽 1.6 格胶囊，均属于 D 级 Minecraft 判定适配，不是原作碰撞体数据。

上述原作行为来自 wiki.gg Boss moveset 与 Bandai Namco 1.04.1 补丁说明。公开页面没有给出 Boss 动作的完整逐帧、精确碰撞体、逐招回血量或腐败积累表；项目 tick、范围、伤害、命中上限和腐败数值继续明确归类为 D 级 Minecraft 适配。

## 7. 仍需实机核验

后续若能取得当前原作版本逐帧录像或可审计游戏参数，仍应核验：四次水鸟爆发内部的精确斩击数与转向曲线、各招独立回血量、第二阶段哪些常规攻击施加腐败、腐败幻影的确切数量与空间顺序、睡眠与腐败抗性在两阶段是否完全一致。核验结果若与本文冲突，应先更新本台账，再修改战斗规格。
