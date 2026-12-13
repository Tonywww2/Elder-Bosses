# Common 配置结构

本项目只注册一个 common 配置文件：

`config/elder_bosses-common.toml`

Forge 1.20.1 使用 `ForgeConfigSpec`，NeoForge 1.21.1 使用对应的 `ModConfigSpec`，两端都以 `ModConfig.Type.COMMON` 注册相同语义的配置树。不得再注册 `malenia-server.toml`、`radahn-server.toml`、独立 client 配置或第二个 common 配置。

## 普通技能默认伤害（2026-11-07）

按每次伤害结算检查攻击力加成，多段连击不将所有命中合并计算。普通技能默认有效攻击力系数：拉塔恩不超过 125%，玛莲妮亚分档提升至 20%–125%；水鸟乱舞每段为 30%，突刺为 100%，幻影连刺终结俯冲为 105%，猩红艾奥尼亚爆炸为 125%。玛莲妮亚原有固定伤害保留。

玛莲妮亚使用 `flat + 当前攻击力 × attack_ratio`；拉塔恩的原作攻击表使用 `flat + 当前攻击力 × 五种通道之和 / 100 × attack_ratio`，因此不能只看拉塔恩的 `attack_ratio` 判断最终比例。82 条有伤害的普通攻击按原作权重等比缩放：最强普通攻击的原始通道合计为 550，统一换算系数向下保留六位小数为 `125/550 → 0.227272`。实际系数仍因原招式不同而不同，例如普通刀斩约 63.64%、狮子斩约 72.73%、重力突进约 100%、最重连段终结约 125%；固定伤害按轻重保留 0–6 点，原通道权重与各伤害类型的占比保留。

投技、魅惑死亡、大荒星陨（含其陨落分身）、开场清场及流血／猩红腐败机制不参与普通技能调整。这里只修改默认值，不增加运行时伤害钳制；所有公式仍可在配置中自定义，包括超过上述默认比例。不迁移或改写玩家现有配置、存档，也不改动外部脚本设置的攻击属性。

定向检查使用 `ConfigPresentationCheck --check-ordinary-damage-defaults <build内输出路径>`，只使用独立内存配置，核对两位 Boss 的普通伤害系数、原作通道权重及轻重比例、排除机制与自定义配置可超过默认比例。

## Configured界面与中英说明（2026-10-01）

客户端安装官方 [Configured](https://www.curseforge.com/minecraft/mc-mods/configured) 后，在主菜单的“模组 / Mods”中选择 **Elder Bosses**，打开“配置 / Config”并选择 common 配置。界面标题和悬浮说明跟随游戏语言：简体中文使用中文，英语使用英文。直接编辑TOML时，同一文件同时显示中文与英文注释。

| 游戏版本 | 加载器 | Configured版本 | 官方文件 |
| --- | --- | --- | --- |
| 1.20.1 | Forge | 2.2.3 | [configured-forge-1.20.1-2.2.3.jar](https://www.curseforge.com/minecraft/mc-mods/configured/files/5180900) |
| 1.21.1 | NeoForge | 2.6.3 | [configured-neoforge-1.21.1-2.6.3.jar](https://www.curseforge.com/minecraft/mc-mods/configured/files/7276577) |

默认build仅生成本项目的模组JAR。需要配置界面时，客户端自行安装上表中的官方Configured JAR。Configured是可选的客户端工具，专用服务器使用本项目主配置即可。原生配置规范直接提供翻译信息，无需Framework。

### 阅读方式

- 当前2074个可编辑项、371个分组。中英文标题与说明已缩短，单位保留在字段标题中。
- 当前默认数值采用本次run主配置，debug默认关闭。新增的命中免疫间隔默认10tick，米凯拉之光默认无敌；配置示例与原生规范保持一致。
- 先调整基础属性、参战与恢复、地面指示器、音效、特效外观等常用分组。拉塔恩`skills.hit_detection`选择命中模式，`skills.grab`控制重复魅惑秒杀。
- 拉塔恩`skills.entries.技能代号`控制选招，例如`skills.entries.swing_combo`和`skills.entries.consort_meteor`。`animations.a编号`、`attacks.a编号`、`projectiles.a编号`、`ground_areas.a编号_e序号`显示项目内部代号。
- 时间标明tick或秒，距离标明格，角度标明度，倍率1表示原值；原BulletParam时间字段用秒，动画与战斗窗口使用游戏tick（20tick＝1秒）。
- 装备需要重启，客户端设置重载生效。Boss基础属性仍按实体属性规则应用；其余技能、机制与逻辑场地设置在服务端配置重载后供已有Boss和进行中的战斗使用。

完整双语默认值见 [主配置示例](elder-bosses-common.example.toml)。仍只注册`config/elder_bosses-common.toml`。32项原复合值展开为标量子项，以便Configured编辑；默认战斗数值和原判定约束保留。验证和构建不修改玩家的游戏配置或存档。

### Boss基础属性开关

```toml
[bosses]
apply_configured_base_attributes = true
```

两个Boss共用，默认开启。开启时，生成、开战、读档及重置按当前配置写入最大生命、攻击力、移动速度、索敌距离、击退抗性、护甲和盔甲韧性的基础值，并保留外部属性修饰器。关闭后跳过基础值写入和随后的血量比例重算，保留实体已有的基础属性，适用于脚本、指令及其他模组修改属性的情况。

开关在服务端配置重载后供下一次属性应用使用，不保存进Boss存档，也不回滚已经应用的数值。实体类型初始属性仍在注册时按配置建立；女武神阶段生命以实体实际最大生命为基准，阶段比例、多人缩放及临时霸体机制保留。

### 玛莲妮亚远程格挡距离

`malenia.targeting.ranged_deflect_distance`默认18格，范围0.1–1024格。一、二阶段的非技能期间，攻击者位置到玛莲妮亚碰撞箱最近点的三维距离达到此值时，格挡该来源的伤害；包括高度差。弹射物仍可在任意距离格挡，已有伤害类型排除规则继续生效。服务端配置重载后，已有Boss立即使用新阈值。

定向检查使用`ConfigPresentationCheck --check-malenia-deflection`，仅验证内存配置默认值、合法范围、重载、距离边界、弹射物与排除类型，以及中英文说明。

### 已移除的入口

固定的物品和方块标签、提示音资源、陨石方块、未使用的预留项、旧选择器参数、内部状态标记以及与动画无关的空参数不再写入主配置。保留伤害、时间、范围、冷却、位移、音量与特效等实际生效数值。当前规范与示例均按新结构生成，不提供旧字段别名或迁移；开发验证不改写游戏配置。

### 2026-10-05：过时入口与优先简化

本轮移除287个可编辑项，新增1个全局预警项；主配置从2341项减少到2055项。

| 调整 | 当前约定 |
| --- | --- |
| 旧光回响、转场返回攻击、转场台词固定tick、旧分身模式与预算 | 不再提供配置入口；当前技能按自身事件和分身链执行 |
| 20011动画的前摇、释放、后摇 | 统一由`promised_consort.phase_transition.duration_ticks`控制，默认140tick；动作、灯光、米凯拉出现、名称与台词同速缩放 |
| 47个逐段预警提前量 | 合并为`promised_consort.skills.hit_detection.warning_lead_ticks`，默认5tick |
| 161个攻击／弹丸命中次数 | 每个免疫窗口固定一次；下一段或`segment_immunity_ticks`到期后可以再次命中，默认10tick |
| 逐段锁点提前量及落点开关 | 按当前制作值固定；保留冲刺、俯冲和分身的目标对齐 |

伤害、技能冷却、范围百分比、命中模式、秒杀投技、米凯拉之光无敌及debug播报仍可配置。唯一转场时长与全局预警读取当前配置，不进入Boss或场地存档。

### 公式与距离档位

拉塔恩普通实战的完整原作连段结束后，在允许衔接的原作窗口提前交还选招；最后一次攻击或召唤事件结束至少6 tick，且本体已落地。尚未执行的连段、投技捕获、转场、星陨和强制硬直继续执行原流程。技能测试控制器的2–4招连发结束后，额外休息由24–36 tick降为6–9 tick。此节奏调整不新增配置项，也不改写运行配置。

玛莲妮亚只在生物对战关闭时执行开场清场。`malenia.opening_sweep.damage`配置清场伤害，`flat`默认20，`attack_ratio`默认4，即20＋攻击力400%。开场动画结束后，在固定20 tick内逐个闪现攻击场内非玩家生物，再返回清场前的位置；不会命中玩家，也不触发命中回血。公式在服务端配置重载后供尚未处理的目标使用，不写入实体存档。

女武神当前每轮连发4–6招，招间间隔1 tick；`malenia.selector`中的一阶段连发后待机默认20–40 tick（1–2秒），二阶段15–30 tick（0.75–1.5秒）。2026-10-21按用户要求同步这四项默认值与当前`run/config/elder_bosses-common.toml`。`melee_distance`默认6格，以水平距离计算；超过该距离时，全部突进类招式乘`gap_close_weight_multiplier`，默认3。它们取代仅针对跑斩的距离阈值与权重字段，不提供旧字段别名。

突刺及长距离位移技能的基准播放速度提高25%，位移、动作、命中和预警同步。二阶段剑技命中范围与刀光在现有范围配置上再乘1.25；踢击、抓取和开花不参与该加成，移动距离不因范围加成而增长。当前配置示例使用这些默认值；验证只使用独立内存配置，不改写`run/config`。

2026-10-15的统一调整直接应用于当前配置计算出的技能：初始前摇乘0.50并按tick取整，命中范围乘1.25，突进类技能的最大距离单独乘1.50。有效段和收招保持现有速度，二阶段原有剑技范围加成继续叠加。转场后首次开花不应用前摇与范围倍率，普通开花应用；腐败区域在配置重载后仍保留该区别。此调整不增加配置项，不改变现有字段与默认值，也不需要改写运行配置。

马莲妮娅在2026-10-06接入原作动作：移除10个被原时间轴取代的次数、角度、撤退距离及逐爆发最大位移／命中配置。`malenia.skills`各动作的时间字段合计控制整套原动作速度，默认保留基准速度；命中窗口随动作同步。幻影参考时间列表为5项，表示4个MC幻影和本体。伤害、回血、范围、冷却、选招权重及腐败数值保留，详见[迁移记录](../migration/malenia-source-migration.md)。

`components`下的时间列表必须保持当前默认值的项数。原生配置规范同时校验整表长度与每项数值，长度错误的列表在加载时恢复为该字段的当前默认值，避免在构建当前技能定义时崩溃；其他有效字段继续保留。验证入口为`ConfigPresentationCheck --check-component-timings`，只使用内存配置。

伤害、回血公式使用独立的`flat`和`attack_ratio`字段；多个公式使用固定顺序的`stage1`、`stage2`等分组。距离分档使用`distance_bands.stage1`至`stage4`，每档有`max_distance`和`multiplier`，最后一档距离为`-1`表示覆盖剩余距离。当前版本不添加旧列表字段或配置迁移。

```toml
[malenia.skills.single_slash.damage]
flat = 1.0
attack_ratio = 0.45

[promised_consort.stagger.distance_bands.stage1]
max_distance = 4.0
multiplier = 1.0
```

上例展示字段格式，技能的准确默认数值以完整示例为准。Configured中这些值均可直接编辑，运行时仍生成原来的公式和距离分档对象。

### 维护与最小检查

展示目录为`assets/elder_bosses/config/presentation.json`，只包含打包的名称和说明，不是额外的用户配置文件。`LocalizedConfigBuilder`为原生Builder添加翻译键和双语注释；两个语言文件使用`config.elder_bosses.<完整配置路径>`与`.tooltip`键。

字段结构改动后，用`tools/shared/config/ConfigPresentationCheck.java --export`导出实际注册规范，更新`tools/shared/config/registered_defaults.json`，再运行`python tools/shared/config/build_presentation.py`。它生成资源、两种语言和完整TOML示例。`--check`检查两个加载器的实际翻译键、注释、分组、默认值与范围，并在独立的`build/configured`目录输出验证文件，不启动游戏。

交付使用默认build生成的模组JAR，输出位于各版本的`build/libs`目录。

## 场地自然刷怪

女武神当前使用31格逻辑半径、结构原点上方48格高度，玩家参战、索敌、越界复位、移动限制和场内刷怪范围统一读取这些尺寸。半径是当前固定规则，不额外增加配置项；已有结构直接使用新逻辑范围，建筑方块和技能命中范围分别由各自资源与技能参数控制。

拉塔恩的默认战斗半径为`promised_consort.arena.logical_radius = 72.0`，从上一版84格降低12格。此值控制场地边界、参与范围和移动限制；技能命中、预警与大荒星陨爆炸范围仍由原有技能参数决定，不随逻辑场地放大。已有配置若保存了其他半径，需将该项设为`72.0`；新的默认值不会自动替换自定义值。建筑仍使用当前v12模板，逻辑半径读取当前配置。

在 `config/elder_bosses-common.toml` 中设置：

```toml
[arena]
allow_natural_spawns = false
```

默认 `false` 禁止女武神和拉塔恩战斗场地内自然生成生物；设为 `true` 恢复原版自然刷怪规则，不会强制刷怪。服务端配置重载后，下一次刷怪判定立即使用新值，无需等待下一场战斗。

自然生成的场地和命令建造的女武神场地均适用，未召唤 Boss、战斗结束或世界重开后仍生效。范围按保存的场地中心、战斗半径及高度边界判断；女武神地下洞厅上方的黑森林不受影响。仅拦截 `NATURAL` 生成原因，不影响刷怪笼、召唤、命令或刷怪蛋，也不会清除已有生物。

## 女武神弹反窗口（V15）

`[malenia.instant_guard]` 使用 `window_ticks = 8` 控制攻击前的举盾窗口；窗口延续至该攻击段结束。玩家在窗口内举盾即满足弹反条件，不再使用启动 tick、结束 tick 和重新准备间隔。

新增 `cue_effect_enabled = true` 控制红白光圈。关闭光圈不影响弹反判定或提示音，光圈也不依赖地面范围指示器及一般技能特效的开关。详细行为与当前位移默认值见 [V15 实现记录](../bosses/malenia-blade-of-miquella.md)。

## 配置树

拉塔恩受伤使用Minecraft原版结算，移除其`damage_routing`、`resistance`、`source_multiplier`、`status`及专用入伤类型。`[promised_consort.targeting].ranged_damage_distance = 18.0`按伤害来源玩家到Boss碰撞箱的三维距离判断远程；有效生命伤害可触发Shoot反应，远程模式进入距离默认也为18格。2026-10-05起默认只使用远距离受伤判定，`[promised_consort.ranged_counter].projectile_detection = false`；设为true可启用弹射物命中及发射通知。2026-10-21同步两个Boss的18格默认阈值及当前运行配置，弹射物格挡／反弹规则与远程模式退出条件保持现有设定。当前机制详见[技能配置](promised-consort-source-skills.md)。

项目规范见 [AGENTS.md](../../AGENTS.md)：不要求兼容任何旧配置或旧配置快照。字段、结构和默认值按当前版本直接调整，不增加旧字段别名、自动迁移或历史默认值回退。配置样例和测试同步采用当前设计。

两个 Boss 的 `damage_conversion_ratio` 默认均为1.0；当前run预设的 `capacity_health_ratio` 为玛莲妮亚0.5、拉塔恩0.125。`rapid_window_ticks = 240` 和 `rapid_fraction = 0.25` 控制快速失衡保护：若 12 秒内冲到架势上限的 25%，当次增量停在 25%／50%／75% 档位，后续根据近期伤害速率动态降低转化比例，并以约每 12 秒 25% 的速度继续积累。两个门槛分别可调；已开始的战斗在服务端配置重载后读取当前规则。

| 根节 | 读取侧 | 用途 |
| --- | --- | --- |
| `[equipment.*]` | 服务端权威，登录时同步客户端 | 四件饰品的全部加成、两件武器的伤害/攻速/耐久/附魔能力；重启游戏或服务器生效 |
| `[arena]` | 服务端权威 | 两个 Boss 战斗场地的自然刷怪开关，配置重载后生效 |
| `[indicators]` | 客户端本地 | 技能指示器启用、透明度、透视边框倍率、距离和几何预算 |
| `[skill_vfx]` | 客户端本地 | 全技能粒子特效启用、每 Boss 每 tick 预算和渲染距离 |
| `[malenia.*]` | 服务端权威 | 腐败女神属性、技能、硬直、瞬防和台词数值；场地实现参数固定在代码中 |
| `[promised_consort.*]` | 服务端权威 | 约定之王的属性、参与者、生命周期、伤害、技能、硬直、表现预算；原作技能运行时已接入 |

`indicators.opacity` 和 `skill_vfx.*` 只改变本地渲染，不同步到服务端，也不能影响命中范围或时机。Boss 的实体类型初始属性在注册时读取 common 配置，修改这些初始默认值需要重启游戏或服务器。`bosses.apply_configured_base_attributes`决定生成、开战、读档和重置时是否再次应用当前配置；关闭后，KubeJS `EntityEvents.spawned` 等脚本设置的实体基础值会被保留。技能、机制和演出读取服务端当前配置；客户端只接收所需的权威状态。

玛莲妮亚一阶段的生命池以开战时实体的实际最大生命为基准；二阶段按 `phase_two_health / phase_one_health` 保持配置的两阶段比例，并乘以同一个实际最大生命。两阶段的开始比例及多人生命加成仍按战斗机制配置计算。拉塔恩的 `health_per_extra_player` 作为独立的多人属性修饰作用于实际基础生命，重置时移除，不改写脚本设置的基础值。玛莲妮亚的霸体击退抗性也使用临时修饰，结束后恢复脚本设置的基础值。

所有技能的时间配置使用绝对游戏 tick，20 tick 为 1 秒；不再提供 `cast_speed_multiplier`，也不再对填写的 tick 做百分比缩放。`windup_ticks` 是前摇，`active_ticks` 是释放中，`recovery_ticks` 是后摇。玛莲妮亚单段填写整数，多段使用固定顺序的等长数组；拉塔恩改为逐TAE段配置，允许小数tick，段数量与原事件顺序固定。

玛莲妮亚使用`range_multiplier`；拉塔恩统一使用`skills.range_percent`控制命中范围及对应预警，不改变时间或根移动。伤害公式、冷却、回血及持续区域的独立存续配置继续保留。拉塔恩每个免疫窗口固定一次命中，窗口在下一段或免疫间隔到期时重开。

## 装备与饰品属性

金针、玛莲妮亚的义手刀、无垢金翼盔、拉塔恩的大剑（光）和渐隐光冠的所有效果数值，以及两件武器本体各自的四个数值，均在 `elder_bosses-common.toml` 修改。显示名称已更新；物品、配方和配置分组的注册标识保持当前标识。效果细节见 [装备饰品说明](../accessories.md)。

```toml
[equipment.weapons.consecrated_prosthetic_blade]
attack_damage = 9.0
attack_speed = 1.6
durability = 2300
enchantability = 15

[equipment.weapons.young_lion_greatsword]
attack_damage = 12.0
attack_speed = 1.0
durability = 2400
enchantability = 15

[equipment.curios.golden_needle]
rot_capacity_bonus = 40.0

[equipment.curios.consecrated_prosthetic_blade]
attack_speed_bonus = 0.1
combo_hits_per_stack = 4
combo_duration_ticks = 50
combo_damage_bonus_level_1 = 0.10
combo_damage_bonus_level_2 = 0.15
combo_damage_bonus_level_3 = 0.20
combo_damage_bonus_level_4 = 0.25

[equipment.curios.unalloyed_winged_helm]
rot_capacity_bonus = 40.0
rot_damage_reduction = 0.5

[equipment.curios.young_lion_greatsword]
stagger_damage_bonus = 0.15
gravity_wave_chance = 0.3
gravity_wave_cooldown_ticks = 200
gravity_wave_radius = 6.0
gravity_wave_damage_ratio = 1.0
gravity_wave_slow_level = 2
gravity_wave_slow_ticks = 40

[equipment.curios.circlet_of_fading_light]
holy_damage_reduction = 0.5
holy_damage_ratio = 0.05
```

- `attack_damage`、`attack_speed` 是主手持武器时的总值，包含玩家基础的 1 伤害和 4 攻速；支持小数。
- 加成和伤害比例使用小数，`0.10` 为 10%。减伤与触发概率范围为 0–1；攻速、连击伤害、削韧、波动伤害、圣附伤比例为 0–10。加成、附伤或触发概率设为 0 可关闭对应效果。
- 连击有四层，每层使用独立配置的总伤害加成，不将四个数值累加。默认每四次有效近战攻击叠层，仅在叠层时刷新 50tick 持续时间。每次横扫只计一次。
- `gravity_wave_cooldown_ticks`、`gravity_wave_slow_ticks`、`combo_duration_ticks` 使用游戏 tick，20tick 为 1 秒。成功触发波动才开始冷却；卸下装备和重连不会清除冷却。
- 腐败容量加成范围为 0–1,000,000；连击叠层次数为 1–1,024，连击与缓慢时间为 1–12,000tick，波动冷却为 0–12,000tick，波动半径为 0.1–64 格，缓慢显示等级为 1–256。
- 武器伤害范围为 1–1,000,000，攻速为 0.01–20，耐久为 1–1,000,000，附魔能力为 0–1,000。耐久作用于已有和新制作的武器，损耗保留；附魔能力为 0 时关闭附魔台选项，已有附魔保留。

**修改后重启游戏或服务器。** 数值在启动配置加载完毕后生成快照，文件热重载不会在正在使用的武器或饰品上替换加成。多人游戏以服务端快照为准，登录时同步客户端物品提示、耐久和饰品数值；断开连接恢复本地配置。单人内置服务器的数值不会被客户端快照覆盖。同步不要求安装 Curios，武器本体与头盔栏翼盔效果始终生效。

依旧只使用一个 common 配置文件。追忆和其他材料保持材料用途。金针和两件武器使用已有 `charm` 槽；光冠与翼盔使用已有 `head` 槽，标签以 `replace: false` 追加。翼盔可在普通头盔栏或 Curios 功能头部槽生效，同名装备不重复叠加；翼盔防具本体的护甲、韧性、击退抗性和耐久保留固定注册值。大卢恩弯弧另外使用独立的 `great_rune` 特殊槽，只有一个功能位置，不增加外观槽。

### 大卢恩与神授

```toml
[equipment.great_runes]
default_active_limit = 1
radahn_health_bonus = 0.15
radahn_damage_bonus = 0.15
rally_window_ticks = 80
rally_heal_ratio = 0.5
tame_health = 1.0
taming_enabled = true
```

拉塔恩的生命和伤害加成为比例，默认各提高 15%。玛莲妮亚只将最近一次实际生命伤害保留为虚血，下一次受伤覆盖当前余量并重新计时，默认有效期80tick；以实际造成伤害的50%回血，最多恢复未过期的虚血与缺失生命，每次治疗消耗实际恢复的生命量。有效期和治疗比例仍由配置控制。米凯拉默认把可驯服生物的致命伤改为驯服，保留1点生命。配置范围：默认激活上限1—128，两项拉塔恩加成和治疗比例0—10，虚血时间1—1200tick，驯服后生命1—1024。

这组配置与现有装备一起在启动时加载并同步到客户端。单枚弯弧的 `ElderBossesRuneArc.MaxActiveRunes` 数据可覆盖默认激活上限。操作方式、配方、掉落和两个版本的 NBT 命令见 [大卢恩说明](../great-runes.md)。

## 按Boss控制范围指示器

原有指示器只有总开关，现已在同一个common配置的 `[indicators]` 中加入两个独立字段，默认都开启：

```toml
[indicators]
enabled = true
malenia_enabled = true
promised_consort_enabled = true
```

`malenia_enabled=false` 隐藏腐败女神的范围填充、边框与范围辅助线；`promised_consort_enabled=false` 对拉塔恩生效。另一个Boss不受影响。原有总开关 `enabled=false` 仍优先于两个Boss开关，保持原全局关闭行为。

这是客户端本地的显示配置，不改变伤害判定、服务端预警数据或选招。单独关闭某个Boss的范围显示不会清空共享指示器缓存，仍保留瞬防红色脉冲和独立瞬防音；技能本身的刀轨、重力/圣光等特效继续由原有表现配置控制。显示开关不进入开战快照，客户端配置加载后由渲染时读取；这不是服务端强制所有玩家关闭显示的选项，也没有新增配置文件注册。

## 拉塔恩原作技能

当前只运行重做后的原作Act01–21／30及其条件连段。旧26个项目组合和4个远程变体已移除运行、配置和命名测试入口。逐段绝对时间、伤害／判定／弹丸／效果数值、地形与锁点定义见 [当前技能配置规范](promised-consort-source-skills.md)。不注册旧技能字段或旧快照兼容分支。

指示器复用既有显示规范，近战预警与实际判定使用同一锁定轨迹。神门前高坡出生使用新结构的 `boss_spawn`，开场20010、转阶段20011及大荒星陨3021／3024使用原状态。

## 单次技能测试

```text
/elderbosses test promised_consort source_animation 3010 1
/elderbosses test promised_consort source_act 5 1
/elderbosses test promised_consort source_act 17 2
/elderbosses test promised_consort source_act 20 2
/kill @e[type=elder_bosses:promised_consort,tag=elder_bosses_skill_test]
```

`source_animation`无技能伤害；`source_act`执行原作入口和条件后续，测试实例60秒清理。阶段参数为1或2，可追加出生位置。旧按项目技能名的拉塔恩测试命令不再注册。

## 玛莲妮亚组成段

基础单段技能和既有双连斩、上挑连段、飞行连斩仍使用技能小节的三项整数或数组。以下六招使用 `[malenia.skills.<技能>.components]` 内的三组数组，替代旧的整招三项时间及固定内部间隔，不同时保留两套生效时序。

| 技能 | 组成段顺序 |
| --- | --- |
| `rapid_slashes` | 三次快速刀、延迟终结刀 |
| `grab_impale` | 抓取窗口、贯穿、投掷；成功抓住后按后两段时刻执行 |
| `waterfowl_dance` | 四次突进刀群，各自前摇、释放窗口、后摇 |
| `scarlet_aeonia` | 升空、锁点悬停、俯冲、落地、绽放；腐败区域寿命仍独立配置 |
| `scarlet_plunge` | 刀击、腐败爆发 |
| `scarlet_phantoms` | 五个先行分身、本体俯冲 |

```toml
[malenia.skills.waterfowl_dance.components]
windup_ticks = [32, 4, 4, 4]
active_ticks = [14, 12, 12, 18]
recovery_ticks = [0, 0, 0, 42]
```

## 示例与重载

[elder-bosses-common.example.toml](elder-bosses-common.example.toml) 是完整当前样例；不自动修改用户实际配置或存档。

- `indicators.*`、`skill_vfx.*`、`boss_music.*` 为客户端本地显示值，重载后应用。
- Boss技能、参与者、生命周期、伤害机制和逻辑场地大小读取当前服务端配置，重载后对已有实例生效，不在Boss或场地存档中保存配置副本。
- `bosses.apply_configured_base_attributes`默认开启，Boss在服务端创建实体、开始新战斗和恢复读档时按当前配置写入实际属性，外部属性修饰器保留；关闭后不重写属性基础值。已进入战斗的实际生命池和剩余血量属于运行状态，继续保存和恢复。
- 两位Boss的最大生命属性支持配置范围及多人生命加成，不受原版1024生命上限截断；其他生物仍使用原有属性范围。`equipment.*` 修改后仍需重启游戏或服务器。
- 调试输出开关实时读取；数据包免疫标签按数据包重载规则生效。
- 结构模板只影响新生成竞技场，不重铺已有建筑或改写保存的绑定。
- 配置不增加TAE事件或分身槽次；非法值由加载器规范校正并记录日志。

基础属性专项检查使用现有`tools/shared/config/ConfigPresentationCheck.java --check-boss-attributes <build内输出路径>`，仅以独立内存配置核对默认开启、开关重载、关闭后保留外部基础值、读档修饰器和Boss生命上限，不启动游戏或读取玩家配置。

## 约定之王战斗音乐

### 拉塔恩动作音效

`[promised_consort.nonverbal_audio]` 的 `enabled`、`volume`、`pitch` 控制六类旧项目原创动作音色，读取当前配置，重载后生效。当前触发接入原作TAE的声音、刀光、FXR事件和投射物出生／爆发；时间调整跟随逐段 `windup_ticks/active_ticks/recovery_ticks`。双刀各有动画声源，分身使用自己的位置和更轻的混音；同tick密集圣光共享音效预算，避免柱群叠加响度。音色和原事件绑定固定，音量、音高倍率仍使用此节。

`intro_roar_tick`、`victory_roar_delay_ticks`、`hurt_cooldown_ticks` 保留为未制作人声的预留字段，不影响动作音效。`instant_guard.*` 提示和下列 `boss_music.*` 音乐仍使用各自开关、音量及音高／渐变配置。

### 战斗音乐

`[boss_music]` 是唯一 common 配置内的客户端本地设置，不进入战斗快照：

```toml
[boss_music]
enabled = true
volume = 1.0
distance = 96.0
fade_ticks = 40
```

音量增益范围 0—16，默认 1.0。设为 2.0 时振幅增益为正常音量的两倍，4.0 为四倍，0 为静音；仍受 Minecraft“音乐”和主音量滑块控制。本模组 BGM 的播放通道允许超过 1.0 的增益，淡入淡出及瞬防压低音乐继续按比例生效。距离范围 16—256 格，淡入淡出范围 1—200 tick。默认 40 tick 即 2 秒。关闭或静音会立即停止本模组音乐。修改不影响技能、伤害及服务器参加资格。

与其他模组的背景音乐冲突时，取消播放前先解析原声音和事件中被替换的声音对象，保留可安全读取的音量／音高状态；不分配播放通道。此顺序用于兼容The Midnight 0.6.7等仍会读取已取消音乐实例的控制器，Boss音乐的优先播放规则保持现状。

服务器发送的 HUD 受众资格决定音乐候选。开战播放无合唱循环版，转阶段切到合唱版；同时遇到多只 Boss 时保持当前有效对象，失效后才选择最近对象。脱战、击败、玩家死亡或离开范围时淡出，切换维度和断线立即清理。超过 120 个未暂停客户端 tick 没有状态更新时取消资格；音频资源重载后可重试播放。播放期间抑制其他 Music 类别声音，刀击、瞬防等其他类别保持原行为。

音源为 Matthew Pablo 的《Blackmoor Colossus》CC BY 3.0 循环版本，已规范化响度并加入 8 毫秒循环边界淡化，非原游戏录音改编。试听入口见 [BGM 试听页](../../tools/consort/audio/bgm/audition.html)，完整署名随资源打包。离线状态/渐变/资源检查 391 项通过，实机听感、暂停恢复和音乐冲突仍待用户验收。


### 拉塔恩地面范围与命中模式（2026-09-30）

`[promised_consort.skills.hit_detection].simple_ranges` 默认为 `true`，使用简单地面范围；设为 `false` 使用当前原姿态轨迹判定。两版均显示逐段匹配的地面预警。全部招式的地面范围、轨迹、弹体和投技捕获范围统一由 `promised_consort.skills.range_percent` 控制，100为当前基准；逐段角度、尺寸和技能速度为内部基准。接近与短暂退让距离继续配置。完整说明见[原作技能配置](promised-consort-source-skills.md)。当前拉塔恩技能子树为1559项，主配置合计2083项。

每次成功投技都会在原配对判定时刻结算一次圣属性技能伤害，首次同时施加魅惑。关闭`[promised_consort.skills.grab].instant_kill_enabled`后，再次抓住抓取前已被魅惑的玩家会造成基础投技伤害的2倍，固定伤害与攻击力项一起翻倍；开启时重复魅惑投技仍执行秒杀。普通伤害使用原版护甲、抗性和模组钩子。伤害读取当前配置，重载后生效：

```toml
[promised_consort.skills.grab.damage]
flat = 20.0
attack_ratio = 2.0
```

首次伤害为`flat + Boss当前攻击力 × attack_ratio`，非秒杀重复投技为上述总伤害的2倍，继续应用多人伤害缩放。默认攻击力24时，首次基础伤害68点、重复投技136点；首次投技中途获得魅惑不算重复投技。Boss存档不保存这套伤害字段。

### 生物对战（BvB）

在 `elder_bosses-common.toml` 的 `[malenia.targeting]` 和 `[promised_consort.targeting]` 中分别设置 `creature_combat_mode`。两个 Boss 都默认关闭，配置重载后各自生效。

| 值 | 行为 |
| --- | --- |
| `"disabled"` | 不由生物唤醒，不锁定生物。保留原有技能范围伤害和入伤规则。 |
| `"retaliate"` | 受到符合条件的生物攻击，或其他模组通过 `Mob#setTarget` 指派生物目标时开战。不会主动搜敌。 |
| `"all_living"` | 包含反击和外部指派。没有对手时，每 10 tick 搜索跟随范围和逻辑场地内可见的最近生物，包括中立生物、动物和村民。 |

例如，让拉塔恩主动寻找对手，玛莲妮亚只在受击或被指派时迎战。在已有的两个分组下分别修改这一项即可。

```toml
[malenia.targeting]
creature_combat_mode = "retaliate"

[promised_consort.targeting]
creature_combat_mode = "all_living"
```

- 安排指定对手时推荐双方使用 `retaliate` 并由对战模组指派目标。只把两个反击模式的 Boss 放在一起不会自动开战。可用创造或旁观模式观战，保持区块加载。
- 生物选敌排除自身、盟友、盔甲架、无敌和不可攻击实体。拉塔恩还遵守免疫标签和 `attack_target_policy`，跨模组对战建议保留默认的 `all_living`。空闲且具备攻击属性的对手会收到一次常规目标指派，已有目标不会被替换。对方的 AI 仍决定能否还击。
- 生物可以从场外发起攻击，Boss 保留原有移动边界、阶段保护与远程防御。玛莲妮亚保留开场演出和无敌，开启生物对战时跳过开场清场。拉塔恩按常规结算生物唤醒的首击，玩家宠物的伤害仍按主人权限判定。
- 有有效对手时，即使没有玩家也能持续战斗，生物不占玩家名额，不增加多人缩放。对手死亡、卸载或超出有效范围后重新选敌，没有参战者时按各自脱战配置处理。生物锁定和受击记录不写入存档。
- `creature_target_weight` 默认 0.1，范围 0–1，玩家权重为 1。设为 0 时，有可选玩家就优先选玩家，纯生物对战仍可进行。外部指定的有效目标始终优先。
- `[promised_consort.encounter]` 中的 `roster_enabled` 默认开启，只管理玩家参战名单和权限。关闭后符合条件的场内玩家全部参战。生物对战无需关闭名单。

定向检查使用 `ConfigPresentationCheck --check-creature-combat <build内输出路径>`，验证默认值、合法选项、重载和两个 Boss 的独立设置。

### 非玩家生物的抓取

`malenia.skills.grab_impale.grab_creatures`与`promised_consort.skills.grab.grab_creatures`默认开启，允许投技抓住非玩家生物并结算后续伤害；拉塔恩同样对其施加魅惑和重复抓取秒杀。玩家始终可被抓取，Boss本体、盔甲架和正被另一Boss抓住的实体不会被抓。

米凯拉之光使用升空预警、主光柱扩张和最大范围维持流程，扩张与维持期间随机降下可造成伤害的小光柱。阶段时长复用`skills.projectiles.a205220310/311/312/316/317.life`，默认分别为1.0、3.36、1.1、0.4、0.2动作秒；主光柱最大半径33.25格，小光柱半径1.75格。`skills.entries.light_of_miquella.rain_tracking_chance`控制在范围内玩家周围随机落下的概率，默认0.1。初始落点默认距玩家2.5–5格，预警期间保留这次随机偏移并缓慢跟随，水平修正上限为每动作秒1格，默认0.4秒预警期间最多修正0.4格，落地后固定。字段及判定详见[连续扩张规范](promised-consort-source-skills.md#2026-10-10米凯拉之光连续扩张)。


### 技能播报与数据包掉落（2026-10-01）

`[malenia.debug]` 保留 `state_output` 和 `action_broadcast`；`[promised_consort.debug]` 保留 `action_broadcast`。开关默认关闭，实时读取；技能播报包含新技能流程中的本体动作开始和结束。

主配置已移除全部 `promised_consort.rewards` 字段。约定之王的死亡演出结束后调用原版实体掉落流程，物品由 `elder_bosses:entities/promised_consort` 战利品表控制；默认表为 1 个神与王的追忆及 4–8 个神门碎片。经验沿用原版实体流程，不再手动发放配置奖励。

`[promised_consort.meteor].repeat_mode`默认`cooldown_forced`。总血量65%进入二阶段；首次星陨的`general.meteor_health_ratio = 0.85`直接表示总体剩余生命比例，在一阶段剩余85%时锁血触发。首次门槛触发至技能开始前保留锁血保护；技能开始后的无敌由下列开关控制。首次之后两个阶段均可在冷却结束后释放。`once`为每场一次，`weighted`为冷却后按权重选招；`skills.entries.consort_meteor.cooldown_ticks`默认1200，即60秒，从收招完成后开始；0关闭后续重复。入场传送、下降和落点均限制在场内；落点固定为绑定场地`arena_center`，无绑定时使用开战中心。

```toml
[promised_consort.meteor]
invulnerable = true
```

`invulnerable` 默认 `true`，首次和重复大荒星陨均从升空开始，覆盖空中停留、分身、下降、落地与收招，回到普通战斗后解除。设为 `false` 时，这些阶段按正常受伤规则结算，原动画的无敌事件也不再提供保护。首次释放前的门槛锁血及二阶段转场保护仍独立生效。该开关读取当前服务端配置，重载后对正在进行的星陨生效。

## Boss配置与存档（2026-10-10）

Boss与场地存档不再保存技能伤害、倍率、范围、逻辑半径、瞬防/韧性规则、多人规则或完整配置副本。服务端配置加载或重载后，统一刷新当前配置缓存；已有Boss、技能控制器、投射物和场地边界使用当前值，无须重新召唤或重新开战。基础属性仍按实体属性规则保存和应用。

存档仅保留基础属性与运行状态：当前血量、阶段、参与者、冷却/计时进度、命中记录、已锁定的世界位置及场地结构绑定。动画保存源动作身份和播放进度，恢复时以当前配置重建时钟；不会把动画时长映射写进NBT。网络同步仍可携带客户端绘制边界与动画所需的当前参数，这些同步数据不作为配置存档。

实际已建建筑的方块尺寸、原点、旋转和锚点属于结构信息，修改逻辑半径不会重建建筑，也不会扩大技能命中范围。没有旧配置字段或旧配置快照的兼容/迁移分支，不自动改写游戏配置或存档。

定向检查入口为`tools/shared/config/ConfigPresentationCheck.java --check-live-boss-config <build内输出路径>`。使用独立内存配置核对重载、动作与源动画进度连续性、生命/韧性恢复、场地元数据和35种嵌套运行状态结构；Forge与NeoForge均通过，不启动游戏或访问玩家配置、存档。
