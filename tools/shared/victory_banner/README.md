# Boss victory banner

中文和英文客户端默认显示英文标题，文案可通过语言资源包覆盖。

| Boss | 横幅 | 颜色 |
| --- | --- | --- |
| 拉塔恩 | `GOD SLAIN` | 暖金 |
| 玛莲妮亚 | `DEMIGOD FELLED` | 暖金 |
| 融泥骑士 | `LEGEND FELLED` | 冰蓝，暗紫底 |

- 中央 Cinzel 衬线字和上下渐隐横带随窗口尺寸与 GUI 缩放适配。
- 16 tick 淡入、64 tick 停留、30 tick 淡出，共 5.5 秒。暂停冻结，F1 隐藏 HUD 时隐藏。
- 服务端在拉塔恩执行 `finishDefeat()` 时、玛莲妮亚完成谢幕并以 `KILLED` 移除时，以及石棺大洞的融泥骑士完成沉没时发送独立胜利事件。阶段切换、卸载与普通 discard 不触发。
- 拉塔恩与玛莲妮亚沿用同维度血条受众。融泥骑士在沉没开始时清空血条，结束时重新筛选浅滩内的有效玩家，入口和祭坛处的玩家看不到横幅。
- 客户端按实体 UUID 去重，连续胜利排队（最多 8 个待播）；切维度、退出世界清空，不因 Boss 结束追踪而清空。
- 每条横幅开始淡入时只播放一次 3.5 秒的原创胜利提示音；排队横幅等轮到自己才播放。低钟、D 小调人声和金属余响呼应原作氛围，未采样原游戏录音。可运行 `python tools/shared/build_victory_sound.py` 重建，生成信息见 `tools/shared/victory_audio.json`。
- Forge 与 NeoForge 网络协议版本为 10。协议 8 加入融泥骑士的横幅，协议 9 增加追忆装备配置和特效消息，协议 10 增加骑士命中反馈和特效来源。联机时请同步更新客户端和服务端。

字体为未修改的 [Cinzel Regular](https://github.com/NDISCOVER/Cinzel)，来源、哈希及 OFL 授权随模组打包在 `META-INF/VICTORY-FONT-CREDITS.txt` 和 `META-INF/CINZEL-OFL.txt`。

在项目根目录使用 JDK 21 运行横幅检查。

```powershell
.\gradlew.bat -I tools/shared/check_classpath.init.gradle :1.20.1-forge:writeCheckClasspath :1.21.1-neoforge:compileJava :1.21.1-neoforge:processResources --offline --console=plain
$cp = (Get-Content -Raw versions/1.20.1-forge/build/checks/runtime-classpath.txt).Trim()
$out = 'build/checks/victory'
javac.exe -proc:none -cp $cp -d $out tools/shared/BossVictoryBannerCheck.java
if ($LASTEXITCODE -eq 0) { java.exe -cp "$out;$cp" BossVictoryBannerCheck }
```

实机验收时分别击败三个 Boss，确认身体消失时出现对应横幅和提示音。检查阶段切换和离开追踪时不弹横幅，多人同场能同时看到，暂停、F1、高 GUI 缩放和切维度不留下残影。自动检查覆盖状态计时、音效启动、去重、队列、网络包往返、字体字形和两个加载器的资源输出。
