# 方块贴图

[贴图前后对照](comparison.png) · [祭坛与花丛模型预览](models.png) · [石材拼接预览](facade.png)

共 24 张原生 16×16 贴图。每行 16 个字符，每个字符对应调色板中的一个颜色。`.` 表示花丛的透明像素。预览图仅供离线检查，不参与导出。

- [神殿石材](divine.json) 包含铺石、裂纹和风化石各三种变体，以及砌石、地基、沉积、柱身、柱顶和缠根浮雕。
- [祭坛与植物](shrines.json) 包含两座祭坛的顶面和侧面、圣树祈愿石、巨根、淤泥、白花丛和深紫蜜花。祭坛顶面主纹位于中央 10×10 区域。
- [物品源稿](../items/pixel_sprites.json) 单独管理。楼梯、台阶和栏杆引用对应石材，圣树浅水薄面继续使用原版动态水纹。

在仓库根目录使用 Python 3.10 或更新版本，无需额外依赖。第一条命令导出全部贴图，第二条对照源稿检查现有文件。命令末尾可附加一个或多个不带扩展名的贴图名。

```powershell
python -B tools/blocks/build_blocks.py
python -B tools/blocks/build_blocks.py --check
```

融泥祭坛和蜜花的 Node 脚本也调用此导出器，可用环境变量 `PYTHON` 指定解释器。约定之王竞技场的 `refine_materials.py` 仍可单独检查石材和旋转变体。
