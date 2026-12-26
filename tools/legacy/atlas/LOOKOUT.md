# 街区取景器

用本地街区图纸和游戏贴图检查视线、材质、台阶与剪影。输出为静态离线渲染。看碰撞、触发、补光更新、动画和实际帧率仍需在游戏里确认。

## 运行

从仓库根目录执行。需要带 NumPy 和 Pillow 的 Python 3.10 以上环境、支持 C++17 的 `g++` 或 `clang++`，以及本地已有的 Minecraft 客户端 JAR。首次运行或修改 `lookout.cpp` 后会在 `build/legacy/views/` 自动编译光线投射器。无需 Gradle、独立显卡或运行中的客户端。

```powershell
python tools/legacy/atlas/lookout.py
python tools/legacy/atlas/lookout.py h10 t02 --samples 3
```

若默认 Python 环境缺依赖，本机也可直接使用以下解释器。

```powershell
$python = Join-Path $HOME '.cache/codex-runtimes/codex-primary-runtime/dependencies/python/python.exe'
& $python tools/legacy/atlas/lookout.py h15
```

工具优先读取 Loom 缓存或本机默认游戏目录中的 1.20.1 客户端 JAR，也可用 `--client-jar "完整路径.jar"` 指定。原版模型和贴图只在内存中读取，工具不会下载、导出或提交这些资源。本模组资源从 `src/main/resources/assets` 解析。

| 取景名 | 场景 | 重点 |
| --- | --- | --- |
| `t02` | 方井集市 | 桥下穿行、摊棚颜色和吊链 |
| `h10` | 城墙火线 | 门楼、交错垛墙与侧后高路 |
| `h13` | 排水通道 | 湿砖、灯、浅槽与檐下净空 |
| `h14` | 根与斜撑 | 古根交叠、礼拜堂外立面与远处环廊 |
| `h15` | 礼拜堂 | 从座椅间辨认出口、短梯和横梁 |

不传参数时一次生成表内所有视角。每个默认机位为 1600×900，输出到 `build/legacy/views/<取景名>.png`。可用 `--output` 为单张图另取文件名，避免覆盖默认图。

## 自定义相机

坐标使用 [图册](README.md) 的 `u y v`，+u 向东，+v 向南。镜头位置以眼睛为准。脚底为 (576,122,294) 的玩家站在格子中心时，眼睛约为 (576.5,123.62,294.5)。

```powershell
python tools/legacy/atlas/lookout.py h10 --eye 576.5 123.62 294.5 --target 545.5 125 294.5 --fov 77 --output build/legacy/views/bridge.png
python tools/legacy/atlas/lookout.py h10 --district descent,elphael --eye 842.5 137.62 197.5 --target 842.5 138 245.5 --samples 1 --width 800 --height 450 --output build/legacy/views/lift.png
```

- 默认按取景名调用所属图纸模块的 `build(c)`，只绘制该街区。要比较接缝，可传入逗号分隔的模块名，顺序与实际组装保持一致。也可将 `--district` 设为已导出的 `.ebmap` 文件路径，工具会读取同目录同名的 `.json` 调色板。生成图纸不依赖先跑导出任务。
- `--fov` 是水平视场角。街巷可试 80–90 度，远处塔楼可试 45–60 度。`--reach` 单位为格，最远 224，内存占用随距离的三次方增加。远景被切掉时优先适当提高该值。
- `--sun 0.9 0.56 0.48` 表示从物体指向太阳的方向。`--fog` 为每格雾密度，0 可关雾。`--warm` 从 0 的冷青到 1 的暖赭。`--exposure` 调整曝光。
- `--samples 1` 用于找机位，2、3、4 分别为每像素 4、9、16 条主光线。检查远处细密屋瓦时建议 3。

## 范围和近似

光栅来自真实方块状态、模型继承关系和贴图。工具按轴对齐模型盒逐格求交，计算天空光、方块发光、方向阴影和局部遮蔽。支持方块状态的直角旋转、楼梯、上下半砖和镂空纹理。斜转的单根模型盒按未斜转的边界近似，玻璃、水、树叶着色与色雾按离线预览处理，动态贴图取第一帧。邻接状态按图纸值读取，不模拟方块更新、机关解锁、实体、粒子、资源包或光影模组。发现疑似悬空或穿插时，用坐标回查图纸，避免仅凭远裁切面下结论。
