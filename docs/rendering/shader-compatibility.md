# 自定义着色器与外部光影兼容

游戏内兼容验证日期：2026-10-11。2026-10-18调整了大卢恩的后置队列与透视规则，本次仅完成编译，尚未重跑下述游戏内矩阵。

## 绘制约定

当前9个自定义程序为`consort_energy`、`consort_gravity`、`consort_source`、`consort_source_add`、`consort_source_mask`、`malenia_effect`、`malenia_parry_cue`、`malenia_wings`与`great_rune_energy`。

启用Iris／Oculus光影时，在世界透明物绘制阶段保存相机、投影及模型视图；GameRenderer调用LevelRenderer返回后，光影最终世界合成已完成、第一人称手部尚未清除世界深度时，绑定最终主目标并绘制本模组的世界特效。范围预警保留原有平面透视规则；普通特效、光柱与翅膀继续受深度遮挡，写颜色、不写深度。大卢恩光环作为透视叠加层关闭深度测试，实体和方块均不遮挡它。重力折射读取当前最终场景。结束后恢复投影、模型视图、视口、帧缓冲、程序、混合及深度状态。

大卢恩此前由Curios实体层直接绘制，未进入上述通道。本轮把几何拆到不依赖Curios API的`GreatRuneHaloRenderer`：Curios适配器只在非阴影世界帧中保存实际姿态，内侧符文及最外光电环在合成后统一提交；同一实体每帧只有一份记录，消费、世界开始／结束、离开世界及断线均清理。保存矩阵包含当时的RenderSystem模型视图与Curios身体姿态，重放使用单位模型视图，避免Forge／NeoForge不同相机矩阵布局带来的重复旋转。批次在矩阵恢复之前完成。

普通无光影世界也在Curios捕获姿态，由实体绘制后的世界特效通道提交。背包角色预览位于GameRenderer世界作用域之外，不进入世界队列。三种符文、金色、位置、旋转、光电噪声、双面立体网格及饰品效果保持当前设计。刀光和玛莲妮亚翅膀的骨骼捕获也提前跳过阴影通道，避免阴影相机覆盖可见帧姿态。

Iris／Oculus通过可选公开API反射检测，没有新增编译／运行硬依赖；共享光环几何和世界入口也不引用Curios API。关闭光影、未安装光影模组时使用普通世界后置队列，GUI保持直接绘制。下列历史客户端矩阵主要覆盖启用光影的组合。

## 实测结果

硬件RTX 5080、驱动616.92、OpenGL 4.6。Forge为47.4.10，Embeddium 0.3.31、Oculus 1.8.0；NeoForge为21.1.233，Sodium 0.6.13、Iris 1.8.12。均使用独立测试目录与新建平坦世界，没有读取或改写run及外部游戏配置／存档。

| 平台／光影 | 世界特效帧 | 光环捕获／绘制 | 矩阵恢复 | GUI角色预览 |
| --- | ---: | ---: | ---: | --- |
| Forge 1.20.1 / Oculus / Photon v1.2a | 623 | 606 / 621 | 624 | 通过，15次直接绘制 |
| Forge 1.20.1 / Oculus / Complementary Reimagined r5.8.1 | 633 | 616 / 635 | 634 | 通过，19次直接绘制 |
| NeoForge 1.21.1 / Iris / Photon v1.2a | 644 | 627 / 627 | 645 | 本组未含角色预览 |
| NeoForge 1.21.1 / Iris / Complementary Reimagined r5.8.1 | 644 | 630 / 652 | 645 | 通过，22次直接绘制 |

四组世界检查均取得`SHADER_CHECK PASS`，9个实际ShaderInstance完成链接及测试绘制，无被检查的OpenGL错误；最终帧缓冲、非阴影通道、原版颜色着色器、生产光柱缓存、重力场景捕获和范围预警通过。真实Curios弯弧激活全部三枚大卢恩，第三人称正面／背面截图核对光环跟随与角色遮挡；光环捕获、合成后最终主目标、GUI直接绘制以及模型视图恢复均由专用测试Mixin检查。

背包预览需要创造物品栏的玩家标签。首次NeoForge两组只打开了物品类别，不能算作角色预览；随后补齐明确的玩家标签与GUI绘制计数，在NeoForge／Complementary完成补测，Forge两组直接使用修正后的场景。本轮截图包括50、100、160、210与220tick。各组截图位于`build/shader-compat/<folder>/screenshots`，具体folder及日志路径记录在`build/shader-compat/checks/halo-20261011/summary.json`。

一次NeoForge GUI启动在进入世界前出现AttributeFix／PrickleMC的`ServiceConfigurationError: MinecraftPropertyPlugin not a subtype`。这次没有兼容检查PASS，未计入通过结果；相同参数重启后完成检查。没有修改或替换这些外部依赖。失败日志`neo-complementary-gui.log`与通过日志`neo-complementary-gui-retry.log`均保留。Gradle的`BUILD SUCCESSFUL`不足以确认客户端测试通过，应以`SHADER_CHECK PASS`及截图为准。

## 范围与交付

本轮没有修改片元源码或重新测量着色器GPU性能；性能数据见[性能记录](../performance/shaders.md)。客户端验证包含通道、着色小样、真实光柱／重力／Curios光环和GUI场景，没有进行整场战斗、所有光影设置、所有渲染模组或其他硬件的验收。玛莲妮亚程序在客户端有链接与测试绘制，实际翅膀网格的GPU检查来自既有独立用例，不能将本轮场景称为完整玛莲妮亚战斗检查。

这些自定义特效在合成后绘制，使用自身的颜色与透明度，不进入光影包的G-buffer材质分类、阴影、TAA或泛光处理。这是当前兼容通道的设计范围，不宣称继承每种光影包的后处理。

测试代码只通过`tools/shared/shader_compat.init.gradle`启用；交付前清理两个版本的构建输出，再执行不带检查脚本的默认build。交付JAR必须不含测试类、测试Mixin或内嵌Iris／Oculus／Sodium／Embeddium。执行方法见[兼容夹具](../../tools/shared/shader_compat/README.md)。

两个版本清理后的默认build通过；JAR已核对包含正式光环适配器、几何与9个着色程序资源，不包含兼容夹具、测试Mixin或内嵌光影／渲染模组。构建日志为`build/shader-compat/checks/halo-20261011/release-build.log`，交付路径与SHA-256记录在同目录`summary.json`。
