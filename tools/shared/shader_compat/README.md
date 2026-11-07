# 光影兼容客户端检查

此夹具仅通过`shader_compat.init.gradle`启用。默认build不包含测试类、测试Mixin、优化模组或光影包。所有配置、世界、日志和截图位于`build/shader-compat`，不读取或改写`run`及外部游戏存档。

## 依赖

- Forge 1.20.1：Embeddium 0.3.31、Oculus 1.8.0。
- NeoForge 1.21.1：Iris 1.8.12、其声明的Sodium 0.6.13。
- Photon v1.2a、Complementary Reimagined r5.8.1。

把对应JAR放在`build/shader-compat/deps`，光影ZIP放在`build/shader-compat/packs`。Forge开发启动器会剥离Jar内依赖，需要从原JAR解出`mixinextras-forge-0.3.5.jar`、它内部的`MixinExtras-0.3.5.jar`以及Oculus的`jcpp-1.4.14.jar`，放到同一deps目录。它们仅为开发测试补齐原模组已经自带的依赖；普通安装不需要额外拆包。

## 执行

```powershell
.\gradlew.bat -I tools/shared/shader_compat.init.gradle :1.20.1-forge:runShaderCompat
.\gradlew.bat -I tools/shared/shader_compat.init.gradle '-PshaderPackCheck=ComplementaryReimagined_r5.8.1.zip' :1.20.1-forge:runShaderCompat
.\gradlew.bat -I tools/shared/shader_compat.init.gradle :1.21.1-neoforge:runShaderCompat
.\gradlew.bat -I tools/shared/shader_compat.init.gradle '-PshaderPackCheck=ComplementaryReimagined_r5.8.1.zip' :1.21.1-neoforge:runShaderCompat
```

可追加`'-PshaderCompatCheck=halo-20261011'`为兼容测试目录加独立标签；标签仅允许小写字母、数字与连字符，不改变普通run目录。

客户端自动创建唯一命名的平坦世界，放置石墙和二阶段源动作拉塔恩，在生产同步结构中补充两个固定圣光柱与一颗重力陨石，以避免招式时序或目标移动妨碍图像核对。测试目录允许创造玩家参战，并关闭失焦暂停。实际Curios特殊槽装备激活全部三枚大卢恩的弯弧，测试第三人称背面／正面与背包角色预览（创造模式显式切换到玩家物品栏标签）。50、100、160、210、220tick保存截图，240tick自动退出。

检查实际驱动上10个自定义ShaderInstance的链接与绘制、OpenGL错误、最终帧缓冲绑定、原版颜色着色器未被光影替换、非阴影通道、生产光柱缓存及重力场景捕获。光环专项Mixin检查真实Curios捕获只在非阴影世界发生，绘制在合成后最终主目标，GUI直接绘制，重放前后模型视图矩阵逐值相等；输出捕获／绘制／矩阵恢复／GUI绘制次数。指示器通过测试墙仍应完整可见，光柱下部应被墙遮挡，上部正常显示；退场保留原高度，透明度逐渐降低。测试着色小样只在本夹具显示。

这些场景覆盖本次着色器兼容，不能代替整场战斗、所有光影设置、其他渲染模组或硬件的完整验收。检查日志中的`SHADER_CHECK PASS`与截图后，清理两个版本的构建输出并回到不带init脚本的默认build，确认JAR不包含`checks/ShaderCompatibilityClient`、`checks/mixin/ShaderCheckHaloMixin`或`elder_bosses_shader_check.mixins.json`。

2026-10-04在RTX 5080 / 驱动616.92 / OpenGL 4.6上完成上述四组测试，均通过程序检查及截图核对。Forge为47.4.10，NeoForge为21.1.233。NeoForge矩阵修复后的两组复测也通过；另一次Photon启动复核确认本项目Curios饰品提示不可修改列表异常已消除。

2026-10-11补齐大卢恩内环／光电环的合成后通道及刀光／翅膀的阴影捕获保护。当前范围、结果和路径见[兼容记录](../../../docs/rendering/shader-compatibility.md)。

性能模式与独立GPU A/B测试见[shader_perf](../shader_perf/README.md)，当前测量及优化结果见[性能报告](../../../docs/performance/shaders.md)。性能模式仅在独立目录启用，不修改普通兼容测试的分辨率与效果数量。
