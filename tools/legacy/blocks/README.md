# 双城方块

[方块名与占位](blocks.json) 收录 15 种基础方块、16 种建筑变体和 11 个机关。柱与枝木使用 `axis`，机关使用 `lit`。机关以 `shape` 中的六个整数指定包围盒，坐标为方块内的 0–16 像素。

[石材与木纹](masonry.json) 和 [机关材质](fittings.json) 均为逐像素的 16 行色板稿。和项目 [方块贴图](../../blocks/README.md) 共用网格读取及 PNG 输出。方块模型和物品模型使用两个版本共用的资源目录。楼梯、墙和柱复用原有神殿模型的朝向表。[机关几何](mechanisms.py) 以整数坐标搭出实心零件，使用默认投影保持每格 16 像素。关、开两态保持碰撞范围相同。

在仓库根目录使用 Python 3.10 或更新版本。前两条命令仅需标准库，最后一条离线预览另需 Pillow。预览按实际导出的 PNG 和模型绘制，在 `build/legacy` 中生成 `masonry.png` 与 `mechanisms.png`。预览只展示几何、材质和明暗关系，游戏中的环境光与发光等级由注册端决定。

```powershell
python -B tools/legacy/blocks/build_regions.py
python -B tools/legacy/blocks/build_regions.py --check
python -B tools/legacy/blocks/preview.py
```
