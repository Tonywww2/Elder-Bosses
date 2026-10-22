# 约定之王与米凯拉原作台词核对

日期：2026-10-18。状态：用户选定的开场、转场、投技与魅惑文本已接入中英字幕；本轮不接入对白录音。

## 证据与适用范围

- 文本来自用户本地《艾尔登法环》游戏文件：`/msg/engus/menu_dlc02.msgbnd.dcx`及`/msg/zhocn/menu_dlc02.msgbnd.dcx`中的`TalkMsg_dlc01.fmg`。下表中文、英文均直接按FMG ID读取，非自行翻译。
- 提取目录：`docs/assets/reference/elden_ring/promised_consort_radahn/dialogue/`。提取清单记录原路径、归档和SHA-256；精简核对结果保存在`build/consort-source-dialogue.json`。
- 场景分类参考[Eldenpedia：Miquella](https://eldenring.wiki.gg/wiki/Miquella_of_the_Haligtree)的公开检索条目。该页面直读受限，本轮使用检索返回的完整Dialogue段落，与本地文本逐条比对。
- 拉塔恩三句未使用台词另见[PC Gamer对解包发现的报道](https://www.pcgamer.com/games/rpg/dataminer-unearths-cut-voicelines-from-elden-ring-shadow-of-the-erdtree-s-stoic-final-boss/)。FMG中存在文字不等于正式游戏采用。
- 本轮没有提取配音、测量录音时长或确定字幕精确起止帧。战斗短句的细分触发条件仍需后续核对原作脚本；不能仅依据文本排列推断。

## 开场：米凯拉的画外音

正式版战斗对白由米凯拉承担；不为拉塔恩本人添加未使用的自我介绍。

| 编号 | FMG ID | 原作中文 | 原作英文 |
| --- | ---: | --- | --- |
| 开场1 | 21041000 | 我的锋刃，以及祭典的英雄啊。 | My loyal blade. And champion of the festival. |
| 开场2 | 21041100 | 你们奋战的轨迹，将被永世传唱。 | Both your deeds will ever be praised in song. |
| 开场3 | 21041200 | 如今约定履行，强大灵魂即将归来── | Now, the vow will be honoured, and my Lord brother's soul will return. |
| 开场4 | 21041300 | 成为我的王。 | So that he may be my consort. |

## 二阶段转场：米凯拉出现

| 编号 | FMG ID | 原作中文 | 原作英文 |
| --- | ---: | --- | --- |
| 转场1 | 21050050 | ……哥哥。 | Lord brother. |
| 转场2 | 21050150 | 你终于回来了。 | At long last, you are returned. |
| 转场3 | 21050350 | ……褪色者啊。 | Tarnished one. |
| 转场4 | 21050450 | 老旧律法之王啊。 | Aspiring Lord of the old order. |
| 转场5 | 21050550 | 如果你对罪孽知情，并为世界烦忧── | If you have known sin, if you grieve for this world, |
| 转场6 | 21050650 | 就请你让出路来。 | then yield the path forward to us. |
| 转场7 | 21050750 | 那条路由我米凯拉── | To I, Miquella, |
| 转场8 | 21050850 | 以及我约定的王，拉塔恩前行。 | and my promised consort, Radahn. |

## 投技、魅惑与战斗短句

| 编号 | FMG ID | 原作中文 | 原作英文 | 触发核对 |
| --- | ---: | --- | --- | --- |
| 投技1 | 1070700000 | 我向你发誓── | I promise you. | 首次抓取的一组台词 |
| 投技2 | 1070700010 | 会遵循温柔的法则，开始千年的旅程。 | A thousand year voyage guided by compassion. | 接上句 |
| 魅惑1 | 1070700100 | 让你的思绪充满爱吧。 | Let your thoughts...be only of love. | 公开资料列为再次抓取；接入时对应已有魅惑状态的分支 |
| 战斗1 | 1070600000 | 老旧律法之王啊， | Lord of the old order. | 与下一句同组；公开资料列为投技最终结算，普通击败玩家是否共用尚未确认 |
| 战斗2 | 1070600010 | 一起来吧。 | Let us go together. | 同上 |
| 战斗3 | 1070600020 | 你也一起来吧。 | Come, now. Let us go together. | 本地存在另一变体，使用条件尚未确认 |

用户最新要求投技、魅惑使用游戏原文：中文第二句改为“旅程”，英文两句也改为上述FMG原文。首次捕获显示投技1、2；捕获时已有魅惑状态显示魅惑1，不再复读首次誓言。秒杀资格仍要求捕获前已有魅惑且结算时仍有魅惑。

## Boss战败与战后回忆

目前核对的正式版对白资料没有列出独立的Boss临死台词；项目现有“拉塔恩……我们的约定，终究未能完成。”没有找到原作对应。

以下五句属于战后可观看的米凯拉回忆，不能标为Boss死亡当场的原作对白。

| 编号 | FMG ID | 原作中文 | 原作英文 |
| --- | ---: | --- | --- |
| 回忆1 | 21020000 | 哥哥。 | Lord brother. |
| 回忆2 | 21020100 | 我一定会成为神祇。 | I'm going to be a god. |
| 回忆3 | 21020200 | 所以说，如果我们实现约定， | If we honour our part of the vow, |
| 回忆4 | 21020300 | 请你成为我的王。 | promise me you'll be my consort. |
| 回忆5 | 21020400 | ……我想打造一个温柔的世界。 | I'll make the world a gentler place. |

## 未使用的拉塔恩台词

| FMG ID | 中文 | 英文 |
| ---: | --- | --- |
| 21040000 | ……我是、拉塔恩── | I am Radahn. |
| 21040100 | “红发”拉达冈与“满月”蕾娜菈之子。 | Born of red-maned Radagon, and Rennala of the Full Moon. |
| 21040200 | ……是狮子……也是战士。 | A lion bred for battle. |

这些行属于删减内容，不建议在“还原正式版”的任务中接入。附近`21050000`等宣誓文本也不能仅凭其存在就拼接为正式版转场台词。

## 用户最终选句与接入

| 场景 | 用户选定顺序 | 当前实现 |
| --- | --- | --- |
| 开场 | 1 → 2 → 3 → 4 | 顺序不变；开场动作结束即开战，未读完的字幕继续，第4句不早于开战 |
| 二阶段转场 | 1＋2 → 3＋4 → 5＋6 → 7 → 8 | 合并处用逗号；转场动作结束即开战，剩余字幕继续，7、8不早于开战 |
| 首次投技 | 投技1、2，原作文本 | 成功捕获及配对动画2秒触发 |
| 再次投技 | 魅惑1，原作文本 | 捕获前已有魅惑时使用，不改变伤害与秒杀资格 |
| 击败玩家 | 保持现状 | 不将尚未确认触发条件的战斗短句强行接入 |
| Boss战败 | 保持现状 | 保留“拉塔恩……我们的约定，终究未能完成。”及现有触发逻辑 |
| 战后回忆 | 不添加 | 不注册回忆字幕事件 |

沿用主配置`promised_consort.dialogue.subtitle_duration_ticks`，默认每屏70 tick。2026-10-21：字幕播放与Boss动作、开战时刻及无敌时长分离。开场原作重力突刺`20010`完成后立即交还普通战斗，二阶段按现有转场动作时长结束；无论字幕是否播放完毕，都不额外保留INTRO／TRANSITION无敌。开场字幕默认从第1 tick开始依次显示；转场字幕从米凯拉显现开始。后续句子由独立旁白进度驱动，可以跨越开战继续播放，每句保留完整配置时长；投技可临时打断，结束后继续下一句。旁白不占可选击败玩家队列，队列为0也不会丢失。当前句、下一句、下次播放时刻及开战标记随战斗状态保存；死亡或新的转场取消已过时的旁白。

定向验证：`SourceTimelineCheck --source-dialogue`覆盖选句、标点、开战边界、读档去重、空队列、投技魅惑分支、死亡取消待播句及关闭字幕。
