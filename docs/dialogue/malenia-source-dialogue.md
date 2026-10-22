# 玛莲妮亚原作台词核对与接入

核对日期：2026-10-18。

## 来源

- 文本依据：用户本地《ELDEN RING》游戏，`Data0`中的中英 `menu.msgbnd.dcx / TalkMsg.fmg`。直接读取文本编号，保留各语言正式文本，仅合并同屏换行。
- 公开交叉核对：[Elden Ring Wiki — Malenia / Dialogue](https://eldenring.fandom.com/wiki/Malenia%2C_Blade_of_Miquella#Dialogue)。该页面用于区分正式版与cut content；本项目采用的具体文字以本地FMG为准。
- 本地提取：`docs/assets/reference/elden_ring/malenia/dialogue/`，包含原始文本包、展开FMG和SHA-256清单；该目录为研究资料，不加入JAR。
- 提取方式：现有 `tools/consort/scripts/extract_source_dependencies.ps1` 指定 `/msg/engus/menu.msgbnd.dcx`、`/msg/zhocn/menu.msgbnd.dcx`，再用工作区已有SoulsFormats读取 `TalkMsg.fmg`。
- 中文与英文是原作分别提供的本地化，不能根据英文重新翻译中文。例如一阶段击败玩家的中文包含反问，而英文是身份宣告。

## 已核对文本

| 节点 | FMG ID | 原作中文 | 原作英文 | 本项目使用 |
| --- | ---: | --- | --- | --- |
| 开场 | 20260000 | ……我做了好长的梦── | I dreamt for so long. | 已接入 |
| 开场 | 20260100 | 身体如黄金失色，血液陷入腐败…… | My flesh was dull gold...and my blood, rotted. | 已省略；保留研究记录 |
| 开场 | 20260200 | 堆积了不计其数的尸骸， | Corpse after corpse, left in my wake... | 已省略；保留研究记录 |
| 开场 | 20260300 | 就为了等到那个人归来。 | As I awaited...his return. | 已接入 |
| 开场 | 20260400 | ……好好感受吧。 | ...Heed my words. | 已省略；保留研究记录 |
| 开场 | 20260500 | 我玛莲妮亚，身为米凯拉的锋刃── | I am Malenia. Blade of Miquella. | 已接入 |
| 开场 | 20260600 | 战无不胜的理由。 | And I have never known defeat. | 已接入 |
| 二阶段转场 | 20275000 | ……慢着。 | Wait. | 已省略；保留研究记录 |
| 二阶段转场 | 20275100 | 猩红花朵将再一次怒放。 | The scarlet bloom flowers once more. | 已接入 |
| 二阶段转场 | 20275200 | 见识何谓“毛骨悚然”吧。 | You will witness true horror. | 已接入 |
| 二阶段转场 | 20275300 | 腐败吧！ | Now, rot! | 已接入 |
| 击败玩家·一阶段 | 203900010 | 充分感受到了吗？ 何谓“米凯拉的锋刃”玛莲妮亚。 | I am Malenia. Blade of Miquella. | 已接入 |
| 击败玩家·二阶段 | 203901000 | 用你的身体牢牢记住吧…… | Let your flesh be consumed. | 已接入 |
| 击败玩家·二阶段 | 203901010 | 猩红腐败的滋味。 | By the scarlet rot. | 已接入 |
| 死亡 | 203905000 | 那股力量…… | Your strength, extraordinary... | 已接入 |
| 死亡 | 203905010 | 是为王的器量啊…… | The mark...of a true Lord... | 已接入 |
| 死亡 | 203905020 | 啊，哥哥…… | O, dear Miquella... | 已省略；保留研究记录 |
| 死亡 | 203905030 | 啊，哥哥、哥哥…… | O, dearest Miquella, my brother... | 已省略；保留研究记录 |
| 死亡 | 203905040 | 对不起，玛莲妮亚输了…… | I'm sorry. I finally met my match... | 已省略；保留研究记录 |

## 选择与时序

按2026-10-18用户指定的编号执行，编号对应每个节点的原作台词顺序：

- **开场台词顺序：1 → 4 → 6 → 7。** 默认从开场起算第20、90、160、230 tick各显示一屏；第7句只在已经开战后播放。2026-10-21：开场动作固定80 tick，随后执行最多20 tick清场，即可进入一阶段战斗；尚未播完的字幕在战斗中继续，不延长无敌。
- **二阶段台词顺序：2 → 3 → 4。** 默认第42、96 tick显示前两屏，第150 tick结束转场，恢复战斗后显示最后一句。转场三句向所有正在跟踪Boss的玩家发送，不再因战斗参与名单为空、玩家尚未登记或后加入而剥离字幕。首句在到时后补发；后句按前句实际发送时刻排程，均随存档去重。漏过原时刻或转场中读档时，字幕继续在战斗中补播，不等待字幕、不延长转场无敌。
- **死亡：1 → 2。** 两句合并为一屏，默认第28 tick显示、第98 tick结束；死亡结算恢复原第160 tick。删除呼唤哥哥及道歉的运行时事件和字幕资源。
- 两阶段击败玩家的原作台词均保留。
- 开场与转场动作按自身时长结束，字幕时钟不再控制动作或无敌时长。
- 原作完整开场MQB时间轴为30 FPS，过场约112.73秒；第一句从55.23秒开始，最后一句事件在110.23秒结束，完整独白跨度约55秒。这是研究依据，本项目使用上述压缩时序。
- 游戏文件还含有 `203904xxx` 等废弃死亡台词和其他开场变体，本轮不接入。
- 这是字幕接入；未提取、生成或播放原作配音。
- 当前事件ID、优先级、配置含义与触发时间见[Boss台词规范](boss-voice-lines.md#3-腐败女神)。

## 验证

- `SourceMigrationCheck --dialogue`：选定原作字幕资源、战前与战后分句、每场去重、读档续播、死亡时序恢复、关闭字幕及空队列；追加转场空参与名单的实际出站快照和客户端可见性、错过触发tick、延迟读档及重新开启字幕的回归。
- Forge与NeoForge使用默认build；不启动游戏、不改写用户运行配置或存档。
