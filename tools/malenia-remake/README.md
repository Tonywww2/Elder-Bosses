# 米凯拉的利刃 · 马莲妮娅：全新模型

独立制作的一阶段模型，使用 `minecraft-creature-modeling` skill 的体块、像素密度、骨架与预览工作流。没有覆盖现有马莲妮娅资产，没有修改实体、技能、渲染器、资源注册或构建流程。

## 文件

- `malenia_blade.bbmodel`：可编辑 Blockbench / GeckoLib 工程，内嵌贴图及全部五个动作。
- `geo/malenia_blade.geo.json`：独立 geometry 1.12 导出。
- `textures/malenia_blade.png`：原创像素图集。
- `animations/malenia_blade.animation.json`：独立基础动作导出。
- `preview/index.html`：离线交互预览，可直接用浏览器打开；支持视角切换、旋转、缩放、灰模、动画、慢放与逐帧拖动。
- `preview/model-sheet.png` / `preview/motion-sheet.png`：三视图及单斩分镜。
- `scripts/build_assets.py`：可重复生成上述模型资产的制作源代码。重新执行会覆盖本目录的模型、贴图、动作和预览数据；手工编辑工程前请另存副本。

## 造型与材质

122 个有厚度的方块、51 根骨骼。用细长的头身比例、收腰衣袍、压眼翼盔和长刀建立一阶段轮廓；旧金右臂与腿部义肢、暖赤发、暗红披风、灰银锁子甲各自保持清楚的颜色与材质关系。没有使用原作网格或原作纹理。

头盔的翼饰是向外展开的阶梯羽片。手部由掌块、一组四指和独立拇指组成。披风分为三列、每列三段，并有少量大块破损下摆；头发分为五束和末端骨骼。衣裙前后分片，给腿部动作留空间。

图集逻辑尺寸和实际尺寸均为 **256×256**。主表面使用约 **2 像素/模型单位，即 32 像素/方块**，极薄面按整像素取整。先画大色块与明暗带，再加入顺着金属边缘、布褶和发束的像素簇。图案为自行绘制的几何纹样，不描摹原作纹理。逐面 UV 留有一像素延展，使用最近邻采样。

## 五个基础动作

| 动作 | 时长 | 内容 |
| --- | --- | --- |
| `idle` | 3.20 秒，循环 | 微小重心变化、呼吸、披风和发束滞后 |
| `walk` | 1.65 秒，循环 | 克制缓步、对侧摆臂、分片裙摆 |
| `run` | 0.90 秒，循环 | 前倾、屈膝腾空、持刀手稳定、披风拖曳 |
| `slash` | 1.70 秒 | 缓慢蓄势、短时加速、跨身单斩、随动与回正 |
| `hurt` | 0.90 秒 | 短促后仰、下沉和恢复 |

行走与奔跑的脚底接触已烘焙到骨盆关键帧；没有运行时 IK 或实体位移实现。单斩仅是基础展示动作，不包含伤害、判定、位移、音效或特效逻辑。所有循环首尾闭合。

工程面向 -Z，+Y 向上，**+X 是角色的右侧**；旧金义臂位于此侧。Gecko 导出镜像 X，旋转 X/Y 取反；手工修改时应由同一工程统一导出，不混用编辑器坐标与导出坐标。

## 参考

- [项目美术规范](../../docs/art/malenia-art-bible.md)
- [项目参考来源](../../docs/references/malenia-sources.md)
- [原作设定图展示页](https://www.creativeuncut.com/gallery-43/er-malenia-blade-of-miquella.html)：用于观察翼盔、披风、衣袍与义肢；项目参考列表中的本地图片当前缺失。
- 使用的 skill：`C:/Users/Tony/Documents/EX/ForgeDev/MC-Modeling-Skills/minecraft-creature-modeling/SKILL.md`。

## 预览与验证

交互预览使用随目录保存的 Three.js r180，许可证见 `preview/vendor/THREE-LICENSE.txt`，无需 CDN。若希望预览直接保存 PNG 到本目录，可运行：

```powershell
python tools/malenia-remake/scripts/serve_preview.py
```

然后打开 `http://127.0.0.1:8767`。服务只监听本机回环地址。静态页面也可以直接打开，保存按钮此时使用浏览器下载。

仅进行了与资产直接相关的结构检查及模型/动作预览，没有启动游戏、构建模组或进行任何游戏接入。游戏内光照、动画混合与真实战斗表现尚未验证。
