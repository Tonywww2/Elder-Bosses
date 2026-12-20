# 融泥骑士 · 模型与动作

## 原作动作与骨架输入

原始文件保留在[融泥骑士参考目录](../../docs/assets/reference/elden_ring/putrescent_knight/README.md)，包含 64 份 HKX、198 骨主骨架、两个分包的 compendium 和 80 段 TAE 的映射。由 [index_source.py](index_source.py) 生成可读索引。运行时只加载转换后的[动作库](../../src/main/resources/assets/elder_bosses/boss/mounted_trial/motion.bin)。

### 动作转换

1. [source_skeleton.py](source_skeleton.py) 按分包读取轨道和样条，按骨架父子顺序合成平移、四元数和非均匀缩放。每个动作使用自身帧率，时间标记统一换算成 30 Hz 的 TAE 帧。
2. [motion_timing.py](motion_timing.py) 把命中、掷刀、回马等时间点对齐到模组的招式时钟。长短分袭在第 59 tick 前共用姿势，短链第 64 tick 接回长链第 92 tick。辅助马的两次冲锋单独采样。
3. [retarget.py](retarget.py) 以待机首帧校准方块骨架，将 34 份 HKX 转成 36 个状态及两条独立马轨道。通过手掌与刀柄间距判断握持，按招式转腰，喷吐时将马嘴引向预警线。位置量化到 1/128 模型像素，旋转使用四个有符号 16 位分量。每秒 60 帧，每帧 16 个关节。
4. 3024 同时供入场和奔行使用，奔行第 10–36 tick 对应参考帧 47–182。3026 掉头使用服务端弧线与朝向。3003 从头播放，首刀与重砸分别对齐第 14–17 和 32–35 tick。修改曲线时需同时核对 [TrialCombo](../../src/main/java/com/tonywww/elder_bosses/combat/mounted/TrialCombo.java) 的观察和切招时机。
5. 游戏按招式时间插值，连段切换时最多混合 4 tick。实际行进、跳跃和飞刀往返由战斗逻辑决定。落地、失衡和脱战返回沿用程序动作。资源重载时释放旧动作库，读取失败时沿用程序姿势。

仅在需要重做动作库时，从仓库根目录运行 `python tools/mounted/retarget.py`。使用 Python 3.13、NumPy、SciPy 和 `.workspace-tools/python` 内的 Soulstruct Havok。需要参考目录中的 `expanded/chr` 与 `analysis/tae_bindings.csv`。中间采样缓存在 `build/putrescent-review/hkx`，动作来源、时长与校验值写入 `build/putrescent-review/retarget-report.json`。普通 Gradle 构建直接打包动作库。

## Minecraft模型工程

[Blockbench 5 工程](putrescent_knight.bbmodel)内嵌了图集。在动画页选 `idle` 查看完整持刀姿势。编辑页将刀和泥柱移到角色两边，方便单独调整。工程中的发光变体靠缩放切换，游戏中直接切换 UV 和光照。

![待机、喷吐与掠斩](../../docs/art/putrescent-knight.png)

## 造型依据

按战斗、追忆与大柴刀三张参考图重新搭建方块。鞍座、骑手的脊柱和垂颈分别计算。马后半身向下汇入泥潭，前腿用两段关节贴合地面。沿刀背交错排列骨节，内缘保留三个颅骨。外缘深色泥层比骨面薄。

本地 c5020 的待机动作 20 首帧按每单位 13.5 模型像素换算。表中高度指关节中心，编辑工程按每格 16 模型像素制作。运行时由 [MountedScale](../../src/main/java/com/tonywww/elder_bosses/arena/MountedScale.java) 统一放大至 2 倍，导出到编辑工程时移除这层缩放。完成姿势导出后运行 `node tools/mounted/preview.js --scale` 可生成[与玩家的体型对照](../../docs/art/putrescent-scale.png)。游戏坐标采用 Y 向上、Z 向前。为适应碰撞箱和近距离观察，游戏中收短了头颈和双手的前伸距离。

| 尺度 | 参考 | 游戏待机首帧 |
| --- | ---: | ---: |
| 马头高度 | 39.7 | 40.0 |
| 骑手头部高度 | 45.0 | 44.94 |
| 高侧肩关节 | 59.8 | 59.0 |
| 低侧肩关节 | 45.7 | 46.0 |
| 双手间距 | 36.3 | 36.0 |

## 运行方式

- [骑手](rider.js)、[马](mount.js)、[大柴刀](cleaver.js)和[像素材质](pixels.js)由 [build.js](build.js) 组合为 [512² 图集](../../src/main/resources/assets/elder_bosses/textures/entity/mounted_trial.png) 和[体块数据](../../src/main/resources/assets/elder_bosses/boss/mounted_trial/parts.json)。相同材质、尺寸和花纹共用 UV。每行依次存中心、边长、UV 原点。发光体额外存两组变体原点。
- [客户端](../../src/main/java/com/tonywww/elder_bosses/client/render/mounted/)在首次绘制时烘焙体块，资源重载后重新烘焙。动作按招式时钟采样，受击叠加在上身。回旋掷刀第 22 至 74 tick 由独立飞行轨迹绘制。飞行中刀缩至持握时的 60%，使旋转范围接近原有 0.9 格命中半径。
- [PoseExport.java](PoseExport.java) 使用平地和示例目标，记录 38 段动作。高度起伏、朝向、失衡时长和攻击目标在实战中实时变化。工程按位置 0.035 像素、旋转 0.2 度、缩放 0.002 的单通道容差减帧。游戏不加载编辑工程和逐帧记录。
- 工作台为单向导出。重新生成会覆盖同名工程。手工修改前请另存副本，需进游戏的调整应同步回几何脚本、动作转换脚本或 Java 姿态代码。

第十六轮导出 32 段动作，共 1,758 帧，含独立受击预览。可查看 [重砸和三连斩的离线动图](../../docs/art/putrescent-motion.gif)，或在工程中对照 `split` 和 `short_split` 的回鞍过程。

## 泥潭

[泥面纹理](../../src/main/resources/assets/elder_bosses/textures/entity/mounted_mire.png)使用 64×64 像素无缝平铺，每格对应 16×16 像素。运行 `node.exe tools/mounted/mire.js` 单独刷新。[着色器](../../src/main/resources/assets/elder_bosses/shaders/core/mounted_mire.fsh)按世界坐标取样地面，后躯用环绕坐标，底部几行逐步切换到地面取样。[移动预览](../../docs/art/putrescent-mire.gif)采用离线示例轨迹。Blockbench 内保留静态方块泥座。

## 战斗音频

在仓库内打开[离线试听页](audition.html)，可以循环配乐、切换阶段和叠放动作音效。页面使用游戏实际加载的 Ogg 文件。游戏中音效还有空间衰减、位置和音高变化。

- [music.py](music.py) 合成两段 6/8 拍的循环曲，每段 48 秒。第一段 *Lost Procession* 保留低弦和蹄鼓之间的空拍。第二段 *White Current* 用高弦和玻璃音色接续主题。以 32 kHz 立体声流式播放。
- [effects.py](effects.py) 合成 16 个 44.1 kHz 单声道效果。蹄声和挥刀各有两个变体。掷出和召回各占一秒，对齐飞行的 20 tick。
- 如需重新合成，从仓库根目录分别运行 `python tools/mounted/music.py` 和 `python tools/mounted/effects.py`。使用 Python 3.13、NumPy、SciPy 和支持 libvorbis、ebur128 的 FFmpeg，可用环境变量 `FFMPEG` 指定可执行文件。脚本会覆盖对应声音文件。常规构建直接使用仓库内的成品。

## 刷新模型资源

从仓库根目录用 Node 22.17 和 JDK 21 执行。第一条命令只生成游戏资源。后续步骤用于重新导出工程与静态预览。

```powershell
node.exe tools/mounted/build.js
.\gradlew.bat -I tools/shared/check_classpath.init.gradle :1.20.1-forge:writeCheckClasspath --offline --console=plain
$cp = (Get-Content -Raw versions/1.20.1-forge/build/checks/runtime-classpath.txt).Trim()
$out = 'build/putrescent-review/rig'
javac.exe -proc:none -cp $cp -d $out tools/mounted/PoseExport.java
java.exe -cp "$out;$cp" com.tonywww.elder_bosses.client.render.mounted.PoseExport
node.exe tools/mounted/workbench.js
node.exe tools/mounted/preview.js
```
