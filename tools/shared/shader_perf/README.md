# 着色器性能检查

使用项目已有LWJGL与Gson依赖，不安装额外运行库。测试工具不加入默认build。

## 独立GPU测量

```powershell
./tools/shared/shader_perf/run_gpu.ps1 -OutputDirectory build/shader-perf/benchmark
```

使用可运行项目Gradle的JDK及javac。创建隐藏OpenGL 3.3上下文与1920×1080 RGBA8目标，直接读取10个生产着色器的JSON、顶点和片元源码；覆盖能量19种模式、玛莲妮亚刀光和花瓣两个独立程序、格挡提示2种模式、翅膀正常/待机/折叠3种状态、4种单用途程序、大卢恩能量环正面／侧面，共32个用例。翅膀使用原16×20、双侧、三层网格。

只检查花瓣状态隔离时使用 `-AeoniaOnly -ReferenceDirectory <修复前core着色器目录>`，不执行全量性能测量。该模式以实际512面花朵和原贴图比较原正常贴图分支与当前独立花瓣程序，复现原未贴图分支的白色外观，并检查前置绘制模式／纹理单元变化、刀光／地面程序等价和末尾低alpha淡出。结果为 `aeonia.json` 与 `images`，仅为离线GPU回归检查。

只核对大卢恩外环时使用`-GreatRuneEnergyOnly`，只编译并运行该程序的两个视角。预览采用64段、8面管状包络，使用生产着色器和加色混合，在三个时刻输出黑底图像；不会重复其他特效检查或启动游戏。

2026-10-10已移除战斗边界雾及专用着色器；当前贴地线使用原版线条程序，不属于此自定义着色器测量。边界同步、圆形轮廓、靠近显现及局部弧段使用现有`SourceTimelineCheck --arena-boundary`专项检查。

每个用例预热96次，默认计时96个GPU查询，每个查询连续绘制8次。`GL_TIME_ELAPSED`结果除以8报告单次绘制GPU时间；读取发生在计时区间之外。EffectTime与GameTime在A/B中使用相同的逐查询时间。输出`gpu.json`与0、3.75、17.5秒图像，对应Progress为0.05、0.37、0.95；不能把这里的GPU时间当作整帧时间或FPS。

需要调查尾部异常时可使用`-Samples 288`，必须是24的倍数，范围24–1536。结果保留按提交顺序的原始GPU计时，A/B图像记录最大通道误差、变化像素数与平均误差。不要通过反复测量选择最好的一次。

外环网格直接读取生产`GreatRuneEnergyMesh`。工具另用旧公式核对3种半径、6种年龄的全部2048个四边形顶点，要求xyz/uv逐值一致；交错测量旧／新实现写入等价顶点数组的CPU时间，复用数组，不包括姿态变换、Curios调用及缓冲提交。GPU与CPU计时顺序执行。

优化前先复制当前core着色器目录至`build/shader-perf/reference-shaders`，优化后运行：

```powershell
./tools/shared/shader_perf/run_gpu.ps1 -OutputDirectory build/shader-perf/optimized -ReferenceDirectory build/shader-perf/reference-shaders
```

同一上下文交错测试A/B，按相反顺序提交12个查询的批次，降低频率、温度和顺序差异。`reference-images`与`images`使用相同参数，适合逐像素核对。参考源码仅为可清理的build产物。

## 实际光影客户端

使用[兼容夹具](../shader_compat/README.md)的`shaderPerfCheck`标签：

```powershell
./gradlew.bat -I tools/shared/shader_compat.init.gradle '-PshaderPerfCheck=baseline' :1.21.1-neoforge:runShaderCompat
./gradlew.bat -I tools/shared/shader_compat.init.gradle '-PshaderPerfCheck=optimized' :1.21.1-neoforge:runShaderCompat
```

Forge改为`:1.20.1-forge:runShaderCompat`，Complementary追加`'-PshaderPackCheck=ComplementaryReimagined_r5.8.1.zip'`。运行目录按标签分开；优化之前收集完四组baseline，再改生产源码，随后收集四组optimized。不要同时启动多个GPU测试。

夹具强制1920×1080窗口、关闭VSync并限120FPS，注入32个圣光来源、12个重力来源和16个平面指示器；实际绘制继续遵守生产预算。每帧替换自身注入的实例，避免累积重复项。60tick预热后，每隔一帧以异步GPU时间戳和CPU计时记录12个阶段与完整特效阶段；240tick保存`shader-performance.json`并退出。无同步GPU等待发生在被测客户端帧内。

CPU计时包括生产绘制准备与提交，完整阶段还含夹具计时标记的共同开销；不包含光影包世界合成、实体模型及整个游戏帧。玛莲妮亚在此压力场景中未生成，其着色器由独立GPU用例验证，不能使用客户端空阶段的数值判断玛莲妮亚整场战斗成本。

缓存专项核对七种指示器形状、平面投影、范围/朝向/路径变化、分段数及同帧复用。测试完成后执行不带init脚本的默认clean/build，核对两个JAR不含性能工具、测试Mixin或内嵌光影依赖。
