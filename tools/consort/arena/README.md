# 约定之王竞技场制作

当前资源合同见 [竞技场规范](../../../docs/arenas/promised-consort-arena.md)。

`production_manifest.json` 固定两个构建目标的模板与哈希。v13 沿用 v12 的 1.5 倍水平尺寸与 68 格铺装半径。默认逻辑半径为 72 格，场心向神门偏移 5 格。
`resize.json` 描述缩放规则，`resize_source_v11.zip` 保存经原清单校验的完整制作基线；`resize_arena.py --write` 从基线导出，默认只核对，不会反复缩放当前模板。需要 Python 3.10+ 与 nbtlib。
`divine_court.py` 在缩放后的坐标上雕刻神门、残拱、南阶柱列与地面镶花。导出器检查新石作的范围、战区通行、完整地基、唯一祭坛和锚点净空。
`refinement.json` 保留 v11 之前的雕刻来源。`refine_arena.py` 按 `resize.json` 的版本号转交给当前缩放工具。`refine_materials.py` 生成当前 16 像素材质。
网格与原始几何制作输入仍用于重建固定建筑。预览和验证输出写 `build`。

`ArenaNbtAuthoring.java --verify-production` 使用游戏端的NBT读取器与布局解析器核对当前正式模板、分片接缝和四向锚点，不依赖旧的预检目录。
