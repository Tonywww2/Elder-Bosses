# 塔与树 · 街区源稿

所有 Python 图纸以 `(u, y, v)` 绘制，u、v 对应图册的 960×768 平面，+u 向东，+v 向南，y 为真实标高。标注的站点为脚底空气，地砖在 y−1。仪典镇用图中 u 减 2048。导出时统一减去 (480,0,384)，运行时再加所属地块原点。所有方块坐标为整数，填充两端均包含。

在本目录运行 `python build.py` 生成模板数据与机关清单，依赖 NumPy。Java 端按当前区块读取，全部城市共享一份压缩图纸。修改原稿会影响未生成区块，已生成的存档不逐格覆盖。

每个街区模块暴露 `build(c)`。c 是 city.City，直接绘制在同一画布。不依赖运行时随机，禁止写入首领核心、跨过交接线重绘邻区。自定义方块使用短 ID，原版用短 ID 或全 ID，状态如 `spruce_stairs[facing=north]`。不要放带方块实体的容器、床、牌子和刷怪笼。木叶使用 `[persistent=true]`，明水须封闭。门、台阶、栏杆等须画出完整状态。开合机关使用 `marker` 和 `gate`。

| 方法 | 用途 |
| --- | --- |
| `c.set(x,y,z,b)`、`c.get(x,y,z)` | 写/读短 ID 含状态。空气为 air |
| `c.box(x1,y1,z1,x2,y2,z2,b)` | 实心长方体，端点可交换 |
| `c.deck(x,y,z,rx,rz,b)` | 以 (x,y,z) 为站位，地面 y−1，半宽 rx、半深 rz |
| `c.disc(x,y,z,r,b,rz=None,inner=0)` | y 层实心圆、椭圆或圆环，inner 为内半径 |
| `c.marker(id,block,x,y,z,*,target=None,yaw=180,requires=(),flag=None,reward=None,title=None)` | 特殊方块本体。flag 为首次互动物理开关设置的世界标志，可供别处 requires 判断。target 为目的脚底三元组，休息点必填安全站位，yaw 0 南 180 北。title 为新休息点双语元组 (中文,英文)。reward 为 [(物品短 ID, 数量), ...]，个人领取一次。 |
| `c.gate(id,requires,(x1,y1,z1,x2,y2,z2))` | 实体黑棘封格，全条件满足后永久打开 |
| `c.post(id,kind,encounter,(x,y,z),bounds,yaw=0,patrol=None,once=False,tether=None)` | 驻点脚底。bounds 为 6 坐标闭区间，需能包住巡逻终点。patrol 为脚底三元组，tether 为绳索终点。首领队成员设 once=True。精英自动一次。 |
| `c.safe(bounds)`、`c.rot(bounds)` | 安全区和浅水腐败区。休息、传送与升降点自动保留 4 格左右缓冲 |
| `c.waypoint(name,x,y,z)` | 编译时可达性检查目标，脚底位置 |

编号加 t 或 h 前缀，小写下划线。方块清单见 [blocks.json](../blocks/blocks.json)。机关类型用 belurat_gateway / ordina_gateway（地表入口及城内传送门）、legacy_return、legacy_rest、sluice_winch、chain_winch、legacy_lift、ordina_candle、thorn_seal、legacy_cache、legacy_latch。守卫类型用 porter / shuttle_priest / storm_priest / well_beetle / tile_crow / bog_moth / beam_guard / thunder_guard / frost_guard / wind_guard / pole_guard / eave_archer / bell_captain / wick_snipper / wood_beetle / chime_bloom / leaf_stitcher / hollow_claw 以及 ballista_archer / tether_guard / alarm_guard / beam_captain。
