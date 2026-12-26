# 两城驻敌

[塔城设定](../../../docs/arenas/legacy-regions/tower-encounters.md) · [圣树设定](../../../docs/arenas/legacy-regions/tree-encounters.md) · [可编辑模型](blockbench)

18 个工程涵盖 14 个兵种、雷祭手和三种元素执梁卫。每份 `.bbmodel` 内嵌原生像素贴图和全部动作，可在安装 GeckoLib 插件的 Blockbench 中打开。铲足、扁担、秤锤、瞄片、肩牌、双链等均有独立关节。游戏直接读取 `src/main/resources/assets/elder_bosses` 下的 `geo/region`、`animations/region` 和 `textures/entity/region`，工程文件不进模组包。

## 维护

在仓库根目录用 Node.js 22.17 或更高版本运行，无需安装 npm 包。

```powershell
node tools/legacy/mobs/build.js
node tools/legacy/mobs/build.js bell_captain pole_guard
node tools/legacy/mobs/review.js
node tools/legacy/mobs/review.js bell_captain attack 6 16 24 28 44
```

首行重建全部工程和运行资源。第二行只更新指定兵种。最后两行从导出后的文件在 `build/legacy/mobs` 绘制三张总览与单兵双视角分镜。离线光照和相机用于检查接缝与动作，游戏里的位移、预警、伤害归服务器和渲染器管理。

- `people.js` 保存通用步态、衣袖、挑担卒及祭手。`tower.js` 保存执梁卫。`tree.js` 保存撑杆卫、卫长、剪烛人和檐弩手。`crawlers.js` 负责四种甲壳生物。`wings.js` 负责鸦、蛾与风铃花。
- `paint.js` 保存逐格手绘的面具、木纹、织物、包浆和刻度。每模型单位约一像素，用同一纹样的同尺寸面共享 UV，岛间各留一像素扩边。概念图仅供造型及配色参考。
- `rig.js` 以 Blockbench 编辑坐标记录盒心、骨骼枢轴和父级局部动画。角色朝向 −Z，+X 为角色右侧，16 单位为 1 格。导出时按 Bedrock 的 X 轴和顶底 UV 约定转换。时间轴以 20t/s 录入，输出以秒为单位。手改模型后应把更改回写对应源稿，再运行生成器，避免后续生成覆盖。
- `idle` 与 `walk` 循环。`attack` 从起势到恢复结束，`stagger` 为 16t，`death` 为 20t。`special` 对应执梁卫示警、雷牌落雷、霜牌劈梁、风牌横扫、撑杆卫警报和檐弩手操作床弩。逐招时间与 [GuardMove](../../../src/main/java/com/tonywww/elder_bosses/region/guard/GuardMove.java) 对齐。

## 阵营与轮廓

第二轮延续项目的原创职能和轮廓，参考公开资料中的材质和服饰分层。未导入外部模型、纹章图案或贴图像素。

- 塔城借鉴[角饰与护甲分层](https://vulkk.com/2024/08/01/shadow-of-the-erdtree-horned-warrior-armor-set-and-swords-guide-location-hd-preview-stats/)和[编绳礼衣](https://eldenring.wiki.gg/wiki/Hornsent_Set)。市集挑担卒背布卷、穿绑腿，祭手戴镂空织架冠。执梁卫、雷牌、霜牌、风牌依次用包角石梁、双叉梁、齿梁、开孔梁区分，盔饰、肩甲、饰牌和背后衣片也各异。
- 圣树采用[金冠和树徽的主题](https://eldenring.wiki.gg/wiki/Haligtree_Knight)，自行绘制三瓣枝纹。尺卫使用单侧肩甲与斜挎的枝纹垂布，钟卫长有双肩翼甲和铜锈残钟。剪烛人佩暗披风和短烛，弩手以弧檐、护颈和黄铜瞄臂标示轮廓。
- 叩瓦鸦以[石羽与金属护具](https://vulkk.com/2024/07/30/shadow-of-the-erdtree-divine-bird-warrior-armor-set-and-accessories-guide-location-hd-preview-stats/)组织覆翼。缝叶虫和螯兽用[腐败环境中的菌簇与花苞](https://eldenring.wiki.gg/wiki/Scarlet_Rot)标示夹刺、壳缝和倒生根。井甲虫背部保留陶瓦，凿木甲虫以木楔、萌枝、年轮与它区别。

总览渲染时会检查相机可见的共面重叠。将上次的 `lineup.png`、`back.png` 和 `action.png` 放到 `build/legacy/mobs/v1/`，再运行 `review.js`，即可另得三张逐对对照图，旧稿在左、新稿在右。
