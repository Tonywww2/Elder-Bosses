# 马莲妮娅原作迁移制作区

当前正式骨架、拟合模型和原动作来自本目录。实施记录与明确缺口见[迁移文档](../../docs/migration/malenia-source-migration.md)。

## 目录

| 目录／文件 | 用途 |
| --- | --- |
| `inputs` | 两阶段旧几何绑定输入副本；不含旧动作 |
| `rig/source_bone_map.json` | 337根原骨骼、坐标与绑定基底 |
| `rig/attachments.json` | 原FLVER挂点到原骨骼的对应 |
| `rig/mesh_refinement.json` | 两阶段拟合与76个腰腹蒙皮控制 |
| `rig/clips`、`conversion_manifest.json`、`mesh_skin_bake.json` | 源哈希、动作误差及烘焙报告 |
| `geo` | 校准骨架与两阶段新骨架模型，可在Blockbench导入 |
| `appearance`、`textures` | 当前两阶段逐面UV布局与512×512像素图集 |
| `rig/ornament_controls.json`、`rig/ornament_motion.json` | 四个裙链装饰关节及其按腿部姿态烘焙的范围报告 |
| `blockbench` | 当前两阶段可编辑工程，内嵌贴图，使用337根原骨架及现行派生控制 |
| `blockbench/malenia_aeonia.bbmodel`、`rig/aeonia_remake.json` | 独立花朵特效工程与原作来源／重制清单，32片折面花瓣 |
| `animations` | 146个原作转换动作；预览当前游戏呈现时导入正式`src/main/resources/assets/elder_bosses/animations/malenia/source`中的动作，包含转场／死亡适配和裙链曲线 |
| `current_assets.json`、`rig/runtime_manifest.json` | 当前正式资源哈希、62个TAE段、52个共用姿态及项目新增入口 |

原作副本／解包结果在`docs/assets/reference/elden_ring/malenia`。`tools/malenia`中的旧几何仅作为绑定输入；其旧92骨骼Blockbench工程和贴图不能覆盖当前正式模型。当前外观工程为本目录的`blockbench/malenia.bbmodel`与`blockbench/malenia_phase_two.bbmodel`，制作细节见[美术规范](../../docs/art/malenia-art-bible.md)。`tools/malenia-remake`保持独立。

## 按依赖生成

1. `scripts/extract_dependencies.ps1`补角色／公共依赖；`inspect_source.py`分析骨架、TAE、路径与行为图；`read_params.ps1`读取同版本完整参数表；FLVER挂点通过共享`tools/consort/scripts/read_source_attachments.ps1`指定c2120源与输出。
2. `scripts/convert_bank.py`完整转换HKX。使用项目`.workspace-tools/python`中既有Soulstruct及匹配compendium；共享数学入口在`tools/consort/scripts`，角色ID、骨架和脚部索引由本包装脚本指定。
3. `scripts/bind_models.py`根据旧输入建立原骨架绑定，再调用`refine_appearance.py`生成当前外观和逐面UV。现行两阶段均使用512×512图集；原动作骨骼与几何控制分别管理。旧网格和旧UV不能直接覆盖新外观。
   - 启动安装了GeckoLib插件及MCP插件的Blockbench，运行`python tools/malenia-source/scripts/blockbench_appearance.py`。脚本通过本机MCP导入新几何，在Blockbench画布中执行`paint_appearance.js`，写出PNG并保存内嵌贴图的工程。默认处理两阶段，`--phase malenia`或`--phase malenia_phase_two`只处理指定阶段。
   - 每次执行会打开新的制作项目并覆盖本目录中对应的生成工程及贴图；有手动修改时先保存另一个工程，并将最终修改回写生成脚本。工程不内嵌完整动作库，需要预览时导入对应的当前原作转换动作。
   - MCP未提供独立导入／导出工具时，脚本先创建Bedrock工程以初始化实体管理器，再调用原生解析器并切换至GeckoLib，最后调用工程编译器；解析设置`switch_to_existing_tab:false`，避免同名几何切回已有工程。必须完成模型解析后再绘制图集，GeckoLib格式插件仍须已安装并启用。
   - MCP服务不可连接且骨骼拓扑未变时，可运行`node tools/malenia-source/scripts/paint_appearance_offline.cjs <@napi-rs/canvas模块路径>`。它执行同一个绘图函数，并以现有原生工程为模板替换方块、UV和内嵌PNG；逐骨核对父子关系、pivot与旋转，保留原分组。骨架不一致时拒绝写入，必须恢复Blockbench导入流程。
4. 核心曲线或腰腹控制改变时运行`scripts/bake_skin.py`。它只烘焙派生控制，不编辑原身体TRS。仅手指等独立绑定变化且蒙皮控制完全相同时，可以复用原烘焙。
5. `scripts/build_contracts.py`接入正式动作、挂点及参数合同，生成原作步行别名，共用导入姿态，更新当前哈希；只删除本脚本目录中不再被引用的`source_*.animation.json`。
6. `node tools/malenia-source/scripts/validate_assets.js`核对当前正式哈希、骨骼与图集；旧`tools/malenia/scripts/validate_assets.js`也指向当前资源合同。

转场20001的正式呈现按用户要求改为跪地、跪姿展翼、起身。`build_contracts.py`对原动作前4秒和已烘焙蒙皮控制一起重新定时，不播放后续倒地部分；制作区原20001及其转换误差报告不变。仅更新此转场时使用`python tools/malenia-source/scripts/build_contracts.py --transition-only`，同步正式动画、行为合同中的适配标注及当前哈希。

死亡9000的原输入是播放语义尚未还原的短附加层，不能直接充当整身死亡演出。正式9000现为明确标注的MC呈现适配：使用制作区原20001的0～6秒完整倒下曲线，保持末姿至8秒；`python tools/malenia-source/scripts/build_contracts.py --death-only`只重生成死亡资源及对应合同／哈希。原9000、原20001和二者的转换报告均保留原内容。

不要只运行旧Blockbench导出脚本，它已禁止覆盖新骨架。改绑定输入后重新执行第3～5步；改核心姿态后重新执行第4～5步。修改配置默认值后按`tools/shared/config/build_presentation.py`说明导出原生规范并同步双语资源。

仅修改外观且骨骼／蒙皮控制定义完全相同时，完成第3步后使用`python tools/malenia-source/scripts/build_contracts.py --appearance-only`。它逐骨核对非几何字段，发布模型与贴图，并更新当前资源哈希；不重写动作。2026-10-06重做保持全部76个蒙皮控制定义不变，复用现有动作烘焙。2026-10-07修正双手、胸口接缝和叠裙后，一阶段260个可见方块，二阶段252个；两者均保留完整原骨架、挂点和原有游戏内2倍尺寸。

当前裙摆按用户反馈采用外裙内侧的8条连续垂链，左右各4条，每条宽0.60模型单位。`joined_skirt_waist`建立随骨盆运动的三层渐宽裙腰；`inner_skirt_chains`按两侧裙片分别计算内侧深度，保留0.06模型单位间距，上端藏入外裙。2026-10-09起每条链使用三段搭接，左右各两个`ornament_chain_*`关节串接于对应裙片控制，关节轴穿过同排四条链的接点。不要改成独立跟随小腿的链段，否则缩放与旋转差异会重新打开断口。`ornament_motion.py`从当前小腿在裙片坐标中的方向生成小幅弯曲，总角度最多12°，烘焙到正式动作和待机库；待机轻微、屈膝时加大，末姿保持时停止变化。没有运行时布料求解。

两阶段前后发束共用`connected_lock`连续端点，旋转后的上下段保持搭接，发丝与链环的图案沿长度延续。当前可见方块数为318／255，节点数1156／972。二阶段包含四个空装饰关节以共用动作。原337根骨架、76个蒙皮控制及512×512图集规格保持当前基准。

一阶段头盔由`fitted_helmet`以独立结构点生成：窄平顶与两侧大斜面相接，加强前倾的两片额甲折成V形，中央三角额脊闭合顶面与眉线，太阳穴独立切角，侧甲为宽直面；四片尖面甲连接前凸鼻梁，颊甲各有主尖片及内折边。结构参考用户提供的Lady Maria头部的倾斜主面和连续折边。`helmet_facet`支持共面三角片和四边片，共享边加小幅搭接闭合；额甲与顶面交点按额甲平面求解，避免非共面四边形被投影后错开。`helmet_wing`按全长0／38%／72%／100%分段，向外弯折0／14／28度并逐段变薄；实体前缘在相同折点连接。获批造型每侧保留一片根部覆羽。以眉部前侧`[0,54.8,-2.4]`为中心的制作缩放保持1.50。

`_profile`、`_outline`、`_surface_matrix`、`_wing_span`与`_helmet_frame`只用于制作，打包UV时转入图集布局并从几何中移除；`paint_appearance.js`按同一局部坐标裁形，其中东西两面的UV横向与局部Z反向。翼面每段仍按全长坐标绘制同一羽纹和透明轮廓。盔壳基础明暗按朝外的面片法向确定并量化到色阶，区分顶面、前面和侧面的宽中暗面。按用户Malenia护甲图集参考，翼盔采用独立橄榄金／浅金色阶，少量角形亮纹配暗刻槽，连续眉边与羽翼主脉提高对比；使用离散色阶与成片杂色，取消邻域混色。眉线、角形刻纹与面甲刻槽按整盔的角度和高度采样，不在每片UV上重复起笔。原头骨与二阶段头部保持各自当前绑定。

肩部依据本地原作27号义臂、8号毛领、5号披风及6／13号衣料网格重建：右肩六块大折面与封闭端盖、盾叶形前甲和方形嵌饰直接使用105节点绑定基底；一阶段左肩为四片宽斜褶袖、分片暗红披风和十片浅色厚毛领。仅改变几何与图集，使用`--appearance-only`发布，不重烘身体或裙链动作。

全身图集延续用户护甲参考的色块层次：义肢与翼盔统一橄榄金／浅金色阶，反光和卷草沿甲片最长轴排列；肩盾、方形肩饰和关节各保留清楚的亮暗结构。上衣斜褶、叠裙纵褶、暗红披风与冷灰内裙使用有限离散色阶和宽色簇，降低无方向杂色。胸腹衣褶及二阶段腐败斑块按共同制作坐标采样，跨蒙皮块连续；发束按`strand_offset + (1-localY) * segmentLength`累计长度绘制。锁链和毛领继续使用原透明轮廓，刀刃按局部Y区分暗刀背与亮刃口。当前纯纹理更新只需MCP绘制两阶段工程并以`--appearance-only`发布，不必重建几何或烘焙动作。

头盔颜色密度与裁形精度分开处理：`helmet_gold`、`wing_gold`、`wing_rim_gold`先按面实际尺寸的每模型单位2像素绘制，再关闭平滑放大到原UV岛；随后按原UV密度重新应用透明裁形，并执行1像素扩边。不要把颜色直接恢复到裁形面的6像素密度，否则会再次与身体常规表面的像素大小不一致。角形刻纹使用较少、较宽的纹样，羽翼按全长绘制五组羽纹并取消细羽枝。纯头盔纹理调整只需MCP处理`--phase malenia`，再执行`--appearance-only`发布；二阶段不必重新绘制。

装饰关节首次加入或修改时，绑定、MCP绘制后运行`python tools/malenia-source/scripts/build_contracts.py --ornaments-only`。它只允许装饰节点变化，逐项核对其他骨骼字段，给现有62个动画条目重算四条装饰曲线，断言身体曲线不变并更新资源哈希。普通全量发布和转场／死亡单独发布也会派生这些曲线；制作区原146个转换动作不被修改。纯几何／UV修改继续使用`--appearance-only`。

Blockbench原生GeckoLib导出会将部分数值舍入到小数点后5位，本轮与制作几何最大差约0.000005模型单位。正式发布使用制作脚本的高精度几何，避免原关节基底因往返导出而改变。编辑时不要移动原骨骼pivot、修改父子关系或删除空控制。

正式资源：

- `src/main/resources/assets/elder_bosses/geo/malenia`：两阶段拟合模型。
- `animations/malenia/source`：52个正式姿态与1个步行／待机别名库；20001与9000包含明确标注的转场／死亡呈现适配。
- `boss/malenia/source_rig.json`、`source_bank.json`：原骨架、TAE、路径、挂点、分支及资料缺口。

所有146段转换动作和原作原件留在制作区。未引用动作不进入运行资源；不删除有效身体通道来压缩文件。服务端姿态缓存共用导入HKX并限制为24个姿态；实际游戏内加载／内存和战斗观感还需验收。

## 最少验证与默认build

`tests/SourceMigrationCheck.java`使用真实配置规范、接触挂点和GeckoLib解析；`tests/SourceModelVisualCheck.java`使用真实骨骼／模型，在隐藏OpenGL窗口生成定点预览。运行时使用对应子项目`build/checks/runtime-classpath.txt`，将`src/main/resources`放在资源搜索路径首位；OpenGL预览另需缓存中与Forge相符的LWJGL3.3.1 Windows native JAR。

世界中的模型和技能统一使用`MaleniaSpatial.SCALE = 2`。资源维持转换基准，修改世界尺寸不用重新绑定或烘焙动作。定向验证尺寸、平面锁敌和高度处理时使用`SourceMigrationCheck --spatial`；`SourceModelVisualCheck --root-transfer`对照放大后真实顶点与服务端身体位移。

`SourceMigrationCheck --movement-control`只验证空中技能暂停原版移动控制时，不会残留转向、横移或跳跃操作，并检查结束后巡航可恢复。该检查不启动游戏、不构造世界。

`SourceMigrationCheck --opening-sweep`只检查20 tick清场调度、阶段连接、普通技能暂停、主配置伤害与重载、中英说明、目标进度／原点保存，以及场地坡地、外侧、屋顶上方和地下边界。`MaleniaOpeningSweep`为项目新增开场机制，使用现有3000斩击姿态；不进入原作动作链或普通选招。清场名单只扫描一次，攻击前复查，前19 tick分批处理，第20 tick返回；正常索敌和参战人数共用水平距离与场地高度带。

`SourceMigrationCheck --combat-movement`定向验证跑斩／抓取接近目标的方向、水鸟分组锁点和禁止转向窗口、选招距离，以及实际执行器的上下命中范围。它使用原路径和当前内存配置，不启动游戏。

`SourceMigrationCheck --ai-pressure`检查当前4–6招连发、一阶段20–40 tick与二阶段15–30 tick的连发后待机默认值、6格水平近战距离与突进增权，并遍历现行技能变体核对加速后路径采样连续、命中与动作同步、二阶段剑技范围加成。突刺与长距离位移类由`MaleniaSourceApproach.playbackSpeed`将共用时钟加速1.25倍；`MaleniaSpatial.slashRangeMultiplier`只扩大命中与显示，不增加根位移。二阶段腐败刀光沿用原刀轨缓存，孢子进入现有每Boss粒子预算。

`MaleniaSourceProgram.WindupClock`只调整首个实际伤害前的准备，再以原有速度执行有效段和收招；源动画、路径、锁点、命中和预警使用同一映射。2026-10-20：地面招式的前摇在此前减半、取整后的时长上乘1.50，再按tick取整；投技独立恢复原作39帧／30fps，即26tick、1.3秒。水鸟、开花、分身突袭、飞翔斩、猩红俯冲与翼扫保留此前的前摇。分身突袭以首个分身伤害为准备结束点，不能只使用本体后续伤害时间。`SourceFrame.rangeMultiplier`为突进位移倍率，`contactRangeMultiplier`为命中倍率，分别应用1.50和1.25，避免相乘后扩大路径。转场开花的`opening`标记让前摇和范围保留原值，其腐败区域保存同一标记用于配置重载。`SourceMigrationCheck --windup`定向检查所有技能变体的前摇、首个伤害、飞天例外、原作抓取时长及姿态／路径时钟。

需要对照一次时序／范围修改时，可在修改前后分别运行`SourceMigrationCheck --snapshot-balance 输出.json`，导出66套当前技能变体，核对非位移事件数、时刻、范围及未修改的伤害参数；该入口需要JVM参数`--add-opens java.base/java.util=ALL-UNNAMED`。快照仅放在`build/malenia-source`，不作为兼容数据。`--ai-pressure`同时验证压缩后每帧路径与渲染姿态时间一致。

`SourceMigrationCheck --waterfowl`只检查水鸟准备后撤、各组加长的追击路径、贴身锁点与起手范围。修改水鸟位移时可使用此模式，不重跑其他招式及资源检查。

`SourceMigrationCheck --aerial-lock`检查飞身斩`flying_slash`在空中持续跟踪目标、下落前固定目标点，且下劈路径与停止位置共用最新锁点。3017及1003031／1003032从原Master升降曲线的最高点确定固定时刻，独立空中变体保留0.3秒起始升空衔接；3032地面接续突刺及开花锁点不参与本次调整。检查覆盖移动目标、目标暂时丢失、固定后闪避、再次施放及两阶段动画时钟，不启动游戏。

`SourceMigrationCheck --aeonia`只检查转阶段／普通开花的地面锚点事件和下降高度基准。`tools/malenia/tests/SkillVisualCheck --aeonia`绘制正式花朵的六个开合／角度视图，检查贴地、范围、生命周期和淡出。2026-10-18花朵已按原作32片花瓣重制，取消旧整体翻转；独立制作入口及资源见[花朵重制说明](../../docs/migration/malenia-aeonia-remake.md)。

`SourceMigrationCheck --transition`检查跪姿保持、展翼顺序和起身衔接。`SourceModelVisualCheck --transition`仅绘制转场的九个时刻，使用正式两阶段模型与翅膀着色器，输出`build/malenia-source/previews/kneel-wing-transition.png`；不重跑其他动作预览。

`SourceMigrationCheck --defense-contact-death`限定检查非技能防御状态／默认9格距离分类、全部技能的小圆接触及路径扫掠、死亡曲线对制作区原完整动作的对应和末姿保持。距离由主配置`malenia.targeting.ranged_deflect_distance`控制；定向配置重载与边界检查使用`ConfigPresentationCheck --check-malenia-deflection`。`SourceModelVisualCheck --death`与`--deflect`分别输出死亡及非技能挥刀的九帧预览，不重跑其他动作。

`SourceModelVisualCheck --appearance`使用当前两阶段模型、图集和真实GeckoLib姿态，检查待机正／侧／背面、水鸟、抓取或跪地、死亡姿势；输出`malenia-appearance-poses.png`与`malenia_phase_two-appearance-poses.png`。仅在`build/malenia-source/model-redesign/before`存在本次修改前的两阶段模型和贴图时额外输出`appearance-before-after.png`；这些基线属于本地验收材料。身体检查隐藏程序翅膀，运行时翅膀继续由原渲染器显示。近景检查可设`-Dmalenia.preview.part=right_hand`、`left_hand`、`chest`、`waist`、`hair`、`helmet`、`shoulders`或`chains`；使用实际UV对应的渲染顶点定位镜头。头盔和肩部以未改动的下颌为参照，锁链以大腿为参照，避免编辑几何后对照视角偏移。可通过JVM属性`-Dmalenia.preview.baseline=目录`和`-Dmalenia.preview.output=目录`指定本轮基线与输出，避免覆盖前一轮对照。

输出放在`build/malenia-source`。不读取或覆盖`run/config`。只有与修改直接相关的验证需要重跑；不自动启动游戏。

默认构建：`gradlew.bat :1.20.1-forge:build :1.21.1-neoforge:build --offline --console=plain`。

使用项目可运行Gradle的JDK。仅交付默认build的本模组JAR，不包装Configured安装包。

## 2026-10-17 已确认的 Minecraft 外观

用户已批准并接入 `candidates/minecraft-2026-10-17` 两阶段外观。主制作区的几何、贴图、UV 布局、Blockbench 工程与纹理生成器均已同步；`refine_appearance.minecraft_planes` 在 UV 打包前应用获批的大折面造型，避免重新绑定时退回旧外观。主要颜色密度保持约 2 像素／模型单位，当前两倍世界缩放及全部骨架变换不变。

确认记录和同姿势对比保存在候选目录。该目录现在是本次验收快照；重新制作使用本目录正常绑定／绘制流程。`SourceModelVisualCheck` 可通过 `malenia.preview.candidate` 读取独立外观，通过 `malenia.preview.player=true` 加入 1.8 格玩家比例参照。

## 技能音效

`execution/MaleniaActionSoundPlan`从最终游戏时间轴生成挥刀、突刺、水鸟、蝶翼、分身、腐败蓄力、开花、冲击等短音效事件；投技贯穿和抛出只在实际抓中后的时间点播放。共用已有 `malenia.nonverbal_audio` 的开关、音量和音调。普通攻击按接触段去重，水鸟额外限制相邻音效间距；持续花朵不逐tick重复播放。命中前的招架提示音已移除，成功招架碰撞反馈保留。

`scripts/build_skill_audio.py`生成10个原创单声道Vorbis文件，编解码核对无非有限采样和削波，来源与峰值记录在`audio/skill_audio.json`。需要NumPy、SciPy及imageio-ffmpeg，或通过 `FFMPEG`指定可执行文件。只更新本次短音效，不处理音乐与旧成功招架音效。`SourceMigrationCheck --audio`检查所有技能、阶段和变体的播放计划及声音资源。
