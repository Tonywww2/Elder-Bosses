# 2026-10-13：实际客户端内存组成与持有关系

本轮使用 Eclipse MAT 1.17.0 分析 **22 份完整堆转储**，以 JFR 分配调用栈、`jcmd` 对象直方图、Native Memory Tracking 和 OpenGL 纹理查询交叉核对。主要结论是：**本模组新增 Java 堆内存的约 91–92% 来自动画全局缓存**。另有约 254.49 MiB 原生图片像素缓冲和一张 256 MiB 粒子 GPU 图集。这三项属于不同存储，分别统计。

本轮没有实施内存优化，也没有改动正式动画、战斗逻辑、用户配置或存档。改动仅涉及选择性启用的诊断工具与报告。此前已实施的渲染缓冲隔离和 Molang 世界引用清理属于这次调查的起点。

## 测量方法与范围

- 每个平台各一组成功的 A/B 实际客户端：保留 GeckoLib、Curios、JEI、AttributeFix、Configured 等相同依赖；对照组移除本项目的类、资源和注册。两组都有相同诊断夹具。
- Forge 1.20.1：Java `17.0.5+9-LTS-191`，GeckoLib 4.8.4。NeoForge 1.21.1：实际运行 Java `21.0.9+10-LTS`，GeckoLib 4.9.2。
- `-Xms256M -Xmx8G -XX:+UseG1GC -XX:NativeMemoryTracking=summary`，JFR 使用 `profile` 设置。
- 独立运行目录；种子 7 的平坦世界，渲染距离 4，模拟距离 5。主菜单、世界空闲、生成两名休眠 Boss 并装备三枚大卢恩、资源重载三次、退出世界五个阶段分别采集。夹具的原始 `bosses-active` 标签实际表示**已生成的休眠 Boss**。
- 外部观察器与夹具通过文件握手，在阶段间停止推进测试步骤，然后执行 `GC.run`、存活对象直方图、默认触发 full GC 的 live HPROF、NMT 和线程转储。观察器完成后才推进下一阶段。
- 表中的 Java 堆数值来自 MAT 可达对象的浅大小总和。它与堆转储前 HeapMXBean 的 `used`、JVM committed 和任务管理器的进程工作集是不同指标。
- 原生像素按堆转储中 `NativeImage.pixels != 0` 的唯一地址与 `size` 求和，不含 malloc 管理开销。GPU 数据来自实际纹理层尺寸、通道位宽和压缩标记，表示纹理存储量，不表示显存实际驻留量。
- JFR 对象分配采样权重表示整个运行期间的累计分配估计。它既不是存活堆，也不是精确累计字节数。

所有成功样本均正常结束。NeoForge 一次初始启动遇到 AttributeFix/Prickle 的 `ServiceConfigurationError`，原参数重试成功；失败样本未纳入比较，未为绕过它修改依赖。另一次姿态缓存测试夹具误把 TAE ID 当作 HKX ID，修正映射后重新运行；失败样本同样未纳入统计。

## 进世界后的 Java 堆差距

单位：MiB。这里没有包含原生图片像素和 GPU 纹理。

| 平台 | 无本模组 | 有本模组 | 新增 |
| --- | ---: | ---: | ---: |
| Forge 1.20.1 | 400.62 | 2037.67 | **1637.05** |
| NeoForge 1.21.1 | 307.73 | 1772.96 | **1465.22** |

按 MAT 对象持有关系分解新增部分：

| 新增组成 | Forge | NeoForge | 证据 |
| --- | ---: | ---: | --- |
| 本模组动画资源 | **1503.54** | **1335.04** | GeckoLib 动画缓存内 84 份拉塔恩资源、53 份玛莲妮亚资源的精确保留集合 |
| 两座竞技场定义 | **110.97** | **110.97** | `PlatformArenaWorldgen` / `PlatformMaleniaArenaWorldgen` 的 Optional 定义，重复引用按对象 ID 去重 |
| 本模组模型几何 | **4.24** | **4.24** | GeckoLib 模型缓存中本模组的三份模型 |
| 剩余新增差值 | 18.30 | 14.97 | 包含配置、注册与其他对象及 A/B 波动；不将全部差值归为单一缓存 |
| 合计 | **1637.05** | **1465.22** | 与上表相同 |

两座竞技场定义中的模板载荷本身约 **93.89 MiB**，是 110.97 MiB 的子集，不能再相加。当前平坦世界即使没有生成竞技场，也会预先加载这些生成数据。退出世界后，两平台的竞技场模板和定义均释放。

配置方面，`LocalizedConfigBuilder.PRESENTATION` 保留约 2.59 MiB，源配置规范 `PromisedConsortSourceConfigSnapshot$Definition.VALUE` 约 1.95 MiB；它们属于上表剩余差值的一部分。多个配置根可能共享对象，不能把所有根的保留大小机械相加。

## 动画：具体对象与引用链

直接 GC root 路径为：

```text
Render thread.contextClassLoader
  → TransformingClassLoader.classes
  → software.bernie.geckolib.cache.GeckoLibCache（Class）
  → ANIMATIONS
  → value[]
  → BakedAnimations
  → 骨骼/通道曲线
  → Keyframe、Constant、缓动参数集合
```

缓存中的模型和动画由类的静态字段持有，进入主菜单时就已经加载，不依赖 Boss 是否存在。退出世界不会释放这份资源缓存。

下表仅统计 **ANIMATIONS 精确保留集合内部**的对象；不混入基础游戏相同类型的对象。Forge 缓存还包含 GeckoLib 示例等约 0.72 MiB，NeoForge 这一组没有加载这些示例。因此完整缓存分别为 1504.28 / 1335.06 MiB，稍大于上表的本模组部分。

| 对象 | Forge 数量 | Forge 浅大小 MiB | NeoForge 数量 | NeoForge 浅大小 MiB |
| --- | ---: | ---: | ---: | ---: |
| Keyframe | 17,312,319 | 660.41 | 17,308,011 | 660.25 |
| Constant | 17,312,691 | 396.26 | 17,308,011 | 396.15 |
| MolangValue | 7,363,873 | 168.55 | 无此包装类 | — |
| ObjectArrayList | 6,804,611 | 155.75 | 6,800,044 | 155.64 |
| Object[] | 694,996 | 103.77 | 692,613 | 103.59 |
| KeyframeStack | 344,526 | 7.89 | 343,569 | 7.86 |
| 其余对象 | — | 约 11.66 | — | 约 11.56 |

MAT 字段抽样确认 Keyframe 持有 `startValue`、`endValue`、`easingType`、`easingArgs`；MolangValue 再持有 Constant。抽到的多个 ObjectArrayList 的 `size` 为 0，并共享空 backing array，但列表对象自身仍占空间。这里只能据抽样确认存在大量这类包装，不能把全部列表都断言为空。

当前压缩后的 5,769,337 个 XYZ 向量关键点展开为 17,308,011 个轴关键帧，与 NeoForge 实际计数一致。文本使用 float32 精度仍会生成这些 Keyframe、数值包装和集合对象。客户端实际堆中的 Constant 数量也没有体现出大规模常量合并，不能用离线工具手工启用压缩缓存的结果替代客户端实测。

内存较大的资源包括：

| 动画资源 | Forge 保留 MiB | NeoForge 保留 MiB |
| --- | ---: | ---: |
| 玛莲妮亚 `source_0003038` | 61.32 | 53.13 |
| 玛莲妮亚 `source_0020002` | 46.03 | 40.16 |
| 玛莲妮亚 `source_0003019` | 45.49 | 39.73 |
| 玛莲妮亚 `locomotion` | 36.82 | 33.41 |
| 玛莲妮亚 `source_0003010` | 31.23 | 27.12 |

所有逐资源数据保存在 `summary.json` 的 `breakdown.*.animation_resources`。只修改战斗姿态 LRU 缓存的上限，无法消除这份 GeckoLib 全局缓存。

## 粒子图片：CPU 与 GPU 各有一份存储

99 个本模组粒子 Sprite 的原生像素合计 **254.49 MiB**。含基础游戏时，Forge 的所有存活 NativeImage 像素为 267.98 MiB，对照组为 13.48 MiB；NeoForge 为 269.67 / 15.18 MiB，新增量相同。

大图的强引用链是：

```text
Minecraft.particleEngine
  → textureAtlas.sprites
  → SpriteContents.originalImage / byMipLevel
  → NativeImage.pixels（原生地址）
```

`s31271_a`、`s31261_a`、`s33025_a`、`s51011_a`、`s31241_a`、`s21091_a`、`s51201_a`、`s51001_a`、`s31251_a`、`s21021_a`、`s31041_a`、`s31101_a` 等单个图像各占 16 MiB；它们包括 2048×2048 图片和同等像素数的长条帧图。PNG 文件的压缩大小不等于展开后的 RGBA 像素大小。

OpenGL 查询粒子图集的结果：

| 平台 | 对照组图集 | 本模组组图集 | 本模组组纹理存储 |
| --- | --- | --- | ---: |
| Forge | 256×256 RGBA8 | 8192×8192 RGBA8 | **256 MiB** |
| NeoForge | 512×256 RGBA8 | 8192×8192 RGBA8 | **256 MiB** |

两个图集均只有 level 0，未启用 GPU 压缩。相对对照组分别新增 255.75 / 255.50 MiB 图集存储。254.49 MiB 是 CPU 原生像素，256 MiB 是 GPU 图集，不能视为同一笔内存，也不能把 GPU 存储直接算成进程常驻物理内存。

NMT 不覆盖 LWJGL/STB 或图形驱动的全部分配，因此原生像素单独从对象中的地址和长度核对。图形驱动、OpenAL 和 malloc 碎片等其余原生开销本轮未逐字节归属。

## 重载峰值：抓到双倍关键帧与 JSON 临时对象

额外一次 Forge 实际客户端运行在资源重载期间、HeapMXBean 报告超过 4 GiB 时执行 `GC.class_histogram -all`。该命令前没有主动 GC，实际附加时的对象浅大小合计 **5.43 GiB**，共 **176,788,017** 个对象。触发采样与附加不是同一时刻。

| 重载窗口中的对象 | 数量 | 浅大小 MiB |
| --- | ---: | ---: |
| Keyframe | **34,624,638** | 1320.83 |
| Constant | 34,625,390 | 792.51 |
| byte[] | 14,497,273 | 744.54 |
| Object[] | 4,895,001 | 409.81 |
| MolangValue | 14,727,746 | 337.09 |
| String | 14,295,088 | 327.19 |
| ObjectArrayList | 13,626,210 | 311.88 |
| Gson LinkedTreeMap.Node | 3,215,791 | 147.21 |
| Gson JsonPrimitive | 8,585,767 | 131.01 |
| Gson LazilyParsedNumber | 8,520,612 | 130.01 |

关键帧正好是稳定阶段的两倍。但 `-all` 包含不可达且尚未回收的垃圾，不能据此声称两代动画都被长期强引用。这份采样确认了重载换代时的对象堆积，同时 JFR 把大量临时分配定位到：

```text
GeckoLibCache.loadResources（异步资源任务）
  → FileLoader.loadAnimationsFile / loadFile
  → IOUtils.toString / StringBuilder / Arrays.copyOf
  → Gson JsonReader / JsonArray / JsonPrimitive
  → 动画烘焙与数值/关键帧对象
```

包含初始加载与三次重载的整个运行中，Forge JFR 累计采样权重约 45.35 GiB，其中 GeckoLib 调用栈约 27.40 GiB；NeoForge 约 43.03 / 24.93 GiB。它们是累计分配估计，不能当作同时存活内存。

GC 日志观察到的堆占用峰值为 Forge 6797 MiB、NeoForge 6419 MiB；额外重载直方图运行达到 7145 MiB。诊断采样、额外 full GC 和堆转储会影响时序，这些数值仅代表本轮带诊断工具的运行。此前不带 JFR/HPROF 的 A/B 结果仍见原有性能记录。

NMT 也解释了为什么进程占用可能明显大于存活堆：Forge 空闲阶段的 Java Heap committed 为 6268 MiB，存活可达对象约 2038 MiB；NeoForge 为 5468 / 1773 MiB。committed 与 used 不能相加，reserved 更不是实际使用。

堆外 NMT committed 在 Forge 为 643.40 MiB、对照组 434.27 MiB；其中 GC 自身约 318.12 / 130.59 MiB。NeoForge 为 546.56 / 436.13 MiB，GC 自身约 186.14 / 83.64 MiB。较大的堆还带来更多 GC 管理开销。这里的 Tracing 包括本轮 JFR 开销，不应算作本模组生产环境缓存。

## 常驻与释放情况

| 阶段 | Forge 无 / 有本模组 MiB | NeoForge 无 / 有本模组 MiB |
| --- | ---: | ---: |
| 主菜单 | 309.14 / 1834.71 | 241.83 / 1594.89 |
| 世界空闲 | 400.62 / 2037.67 | 307.73 / 1772.96 |
| 生成休眠 Boss、装备大卢恩 | 400.60 / 2038.07 | 307.72 / 1773.25 |
| 第三次资源重载后 | 390.67 / 2029.20 | 310.91 / 1778.06 |
| 退出世界后 | 326.57 / 1853.71 | 273.65 / 1629.25 |

两个平台五个阶段的动画缓存均保持各自的同一大小，没有发现三次重载后永久保留多代动画缓存。退出世界后仍保留这份大缓存和粒子 CPU 图片。

Forge 的客户端世界和集成服务器均释放。NeoForge 两组各保留一个 ClientLevel、没有保留集成服务器；MAT 找到的相同持有路径为：

```text
mezz.jei.library.plugins.vanilla.grindstone.GrindstoneRecipeMaker.GRINDSTONE_MENU
  → GrindstoneMenu.slots
  → Slot.container（玩家 Inventory）
  → Inventory.player（LocalPlayer）
  → LocalPlayer.clientLevel / level
  → ClientLevel
```

这个 ClientLevel 的独占保留集合约 2.74 / 2.77 MiB。共享对象不包含在其独占保留大小里；不能用这个数字断言任意存档、任意视距的总世界滞留成本。该路径在移除本项目时也存在，不能将其解释为本项目新增约 1.4 GiB 的原因。

## 单独填充战斗姿态缓存

另一次 Forge 运行依次访问拉塔恩的 81 个 TAE 条目（解析为实际 HKX ID）和玛莲妮亚的 62 个动作条目，经过 GC 后采集两份堆转储。该测试是缓存遍历，不是自然战斗。

| 当前 LRU 中的曲线缓存 | 实例数 | 保留 MiB |
| --- | ---: | ---: |
| 拉塔恩 SourcePose | 8 | 3.88 |
| 拉塔恩 ModelPose | 2 | 0.44 |
| 玛莲妮亚 SourcePose | 24 | 26.34 |
| 曲线合计 | 34 | **30.66** |

玛莲妮亚 SourceBank 整体保留 37.33 MiB，已包含其中的 26.34 MiB 姿态曲线，二者不能重复相加。源事件/动作契约、索引和被冻结的几何文本另有开销。退出世界后这些有界全局源缓存仍存在，世界对象已释放。

这一组约 31 MiB 的曲线缓存与 GeckoLib 全量动画的约 1.47 GiB 是两套不同对象。顺序遍历后的 LRU 状态不是任意技能组合的最大上限；本轮没有声称完整战斗的峰值已经覆盖。

## JAR 大小与内存为何差这么多

当前 Forge JAR 为 152,596,908 字节（145.53 MiB），NeoForge 为 152,564,753 字节。JAR 内动画压缩后约 **85.48 MiB**，解压后的文本约 **263.90 MiB**；运行后又展开为上述约 **1503.54 / 1335.04 MiB** 对象图。

纹理 PNG 在 JAR 中约 45.09 MiB，也会展开为更大的原生像素并被拼入图集。因此 JAR 大小不能直接约束运行时内存；本轮已经具体定位到可优化的对象与资源驻留，不能只用压缩比解释后就放任现状。

## 据此确定的优化顺序

1. **先处理本模组动画全量加载及对象结构。** 消除每轴 Keyframe / Constant / 表达式 / 参数集合的高额对象成本，采用数值曲线和有字节预算的按需缓存。必须同时避开 GeckoLib 对这些资源的全量展开，防止新增一套副本。保留现有动画备份，保持战斗事件、位移和挂点采样的精度，并对普通动作、幻影、预览与两名 Boss 的客户端应用路径一起核对。
2. **处理粒子 CPU 图片和图集。** 先核对实际帧与 UV 引用，再对大图的透明边界、帧布局、辅助材质和加载时机做针对性优化。目标同时降低 254.49 MiB 的原生像素驻留和 8192² 图集预算，逐项检查视觉效果。
3. **将竞技场的大模板加载延后到实际需要时。** 将轻量布局/地面信息与完整方块模板分开，避免普通世界立即展开两座竞技场的约 111 MiB 数据；保留资源重载后的有效性检查和释放逻辑。
4. 使用本轮相同的 MAT/JFR/NMT 检查验证每项改动，分别报告常驻、重载临时对象、committed 和图形资源变化，不用降低 `Xmx` 代替对象优化。

本轮没有完整战斗、长时间多人游戏或原整合包的压力测试，不能据三次重载稳定就排除所有泄漏，也不能从 8 GiB 测试成功推断低内存配置不会溢出。

## 证据与复现

- 汇总：`artifacts/memory-composition-20261013/summary.json`。
- 可移交证据：`artifacts/memory-composition-20261013/analysis-evidence.zip`，含逐资源 MAT 结果、引用链、直方图、NMT、线程转储、JFR、GL/像素清单和诊断源码。
- 22 份 HPROF 原文件共约 39.49 GiB，SHA-256 已写入汇总。2026-10-13 按用户要求清除了原文件、MAT 索引和临时测试目录；汇总中的本地路径仅为历史采样位置。分析记录和证据 ZIP 继续保留，其中不含大堆文件或 MAT 索引。
- 当前两个交付 JAR 的 SHA-256 与此前默认 build 的记录一致，本轮没有重新生成或改写交付包。

复现时使用新的运行标签，避免读取旧的 PID 或快照：

```powershell
$env:JAVA_HOME='C:/Program Files/Java/graalvm-jdk-25.0.4+7.1'
./gradlew.bat -I tools/shared/memory_client.init.gradle -PmemoryCase=with -PmemoryLabel=profile-demo -PmemoryProfile=true :1.20.1-forge:runMemoryCheck --offline --console=plain

# 在另一个终端启动观察器；每轮将 profile-demo 换成新的小写字母/数字/短横线标签。
python tools/shared/memory/capture_heap_profile.py build/memory-client/1.20.1-forge/profile-demo-with --jdk 'C:/Program Files/Java/jdk-17.0.5'

# 对照组改为 -PmemoryCase=without，并使用对应的 -without 目录。
# NeoForge 改为 :1.21.1-neoforge:runMemoryCheck 与对应 Java 21 路径。
# 单独遍历姿态缓存：加 -PmemorySourceCaches=true。
# 重载临时对象直方图：观察器加 --skip-heaps --transient-histogram。
```

MAT 使用[官方独立版](https://eclipse.dev/mat/download/)；本地工具目录为 `.workspace-tools/mat/mat`。分析命令：

```powershell
./tools/shared/memory/run_heap_composition.ps1 -Dumps @('绝对路径/world-idle.hprof') -MatHome '.workspace-tools/mat/mat'
javac -d build/memory-client/jfr-report tools/shared/memory/AllocationProfileReport.java
java -cp build/memory-client/jfr-report AllocationProfileReport '绝对路径/allocations.jfr'
python tools/shared/memory/summarize_heap_composition.py
```

`HeapCompositionReport.java` 通过 MAT 官方 retained-set、dominator 和 GC-root API 导出数据；fastutil map 按其 `key[]` / `value[]` 成对读取。统计时不把对象所属类名当作其所有者，也不把多个重叠根的 retained size 重复相加。[MAT 对象保留关系说明](https://help.eclipse.org/latest/topic/org.eclipse.mat.ui.help/concepts/dominatortree.html)
