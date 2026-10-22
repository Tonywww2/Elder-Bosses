# 原生 16 像素物品贴图

全部 15 件独立物品均直接在 **16×16** 画布上逐像素重绘，包括武器、金针、
翼盔、光冠、材料、追忆、大卢恩弯弧和三种大卢恩。两件武器保留 handheld
模型，其余沿用 generated 模型。18 件方块物品继续使用已有的三维方块模型。

[逐像素源稿](pixel_sprites.json) 的每个字符就是一个像素，使用有限色板和
0/255 透明度。14×14 内部画稿外围补一像素透明边框，直接写成 16×16 RGBA PNG。
运行时贴图没有读取旧图，没有降采样、自动量化、抗锯齿或自动修补轮廓。
原有的大图 source_atlas.png 和 source_prompt.txt 仅保留为历史记录，
不会被任何当前物品生成流程读取。

## 预览和重建

打开[物品图库](gallery.html)，查看原生 16px 和放大显示，并切换明暗背景。
也可直接查看[深色总览](preview.png)或[浅色总览](preview-light.png)。
总览中的放大图只复制原生像素，每张图下方另有 1:1 小图。

~~~powershell
python -B tools/items/build_items.py
python -B tools/items/build_items.py --check
~~~

仅使用 Python 标准库，无额外依赖。生成器不会改写物品模型或游戏逻辑。
更新源稿后重新执行第一条命令即可。大卢恩旧入口
tools/shared/great_runes/build_assets.py 也读取同一份源稿，仅输出四件大卢恩物品
及 Curios 槽位图标，不再单独绘制 32px 图后缩小。

默认 build 完成后可检查两端发布包：

~~~powershell
python -B tools/items/build_items.py --check --processed --packaged
~~~

[资源清单](manifest.json)保存源稿与输出哈希，[检查记录](validation.json)记录注册覆盖、
原生尺寸、颜色数量、透明边界与资源引用检查。仅在执行相应选项后才记录处理资源
和 JAR 校验通过。游戏内手持姿态及光照不属于静态贴图检查。

重绘前的贴图和作者工具备份位于
backups/items/20261018-before-native16.zip。
