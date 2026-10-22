# CurseForge 发布

项目 ID：`1759189`。发布插件与 JEI-Optimize 参考项目一致，固定为 `me.modmuss50.mod-publish-plugin` 2.1.1。
发布只使用默认 `build` 的两个运行 JAR，不上传 sources、开发 JAR、Configured 或其他依赖 JAR。

## 本地环境

使用项目 Gradle Wrapper，守护进程由 `gradle/gradle-daemon-jvm.properties` 固定到 Java 25；
Forge 的运行目标仍为 Java 17，NeoForge 为 Java 21。无需改动系统 `JAVA_HOME`。
如需指定 Wrapper 的启动 JDK，给脚本传入 `-JavaHome 'JDK目录'`，仅影响本次脚本进程。

凭据按顺序读取：

1. 进程环境变量 `CURSEFORGE_TOKEN`。
2. Gradle 用户目录中的 `gradle.properties`：`curseforge.token=你的令牌`。
   未设置 `GRADLE_USER_HOME` 时目录为 `%USERPROFILE%\.gradle`。

可复用参考项目已使用的用户级令牌。令牌需要有此项目的发布权限；不要把令牌写进仓库、命令参数或日志。
本次配置检查仅确认用户级令牌已存在，没有复制或显示令牌，也没有验证远端权限。

## 使用

```powershell
# 构建并预演，不上传；不需要真实令牌。
.\scripts\dryrun.ps1

# 构建完成后列出 JAR，并询问是否上传。
.\scripts\publish.ps1

# 无交互发布，可用于外部 CI 或其他自动化调用。
.\scripts\publish.ps1 -Yes

# 临时覆盖发布频道。
.\scripts\publish.ps1 -Yes -ReleaseType beta
```

每次发布前修改根目录 `gradle.properties` 的 `mod.version`，并将 `CHANGELOG.md` 更新为本次发布说明。
`CHANGELOG` 环境变量可覆盖本次说明。`curseforge.releaseType` 默认 `release`，也可设为 `beta` 或 `alpha`。

根任务 `publishAllVersions` 先完成两端默认构建，再串行发布。也可以直接运行：

```powershell
.\gradlew.bat publishAllVersions -Ppublish.dryRun=true
.\gradlew.bat :1.20.1-forge:publishMods -Ppublish.dryRun=true
.\gradlew.bat :1.21.1-neoforge:publishMods -Ppublish.dryRun=true
```

删除 `-Ppublish.dryRun=true` 就会真实上传。Gradle 直接调用不询问确认。
dry-run 不上传文件，使用占位令牌；预演产物由插件保存在各版本的 `build` 目录。
它不会验证真实令牌权限，也不代表 CurseForge 已接受或审核文件。
如果一个版本上传成功、另一个失败，先确认已上传的文件，再单独发布失败版本，避免重复上传。

## 文件元数据

| 目标 | 默认发布文件 | Java | 加载器 |
| --- | --- | --- | --- |
| 1.20.1 | `versions/1.20.1-forge/build/libs/elder_bosses-forge-<版本>+1.20.1.jar` | 17 | Forge |
| 1.21.1 | `versions/1.21.1-neoforge/build/libs/elder_bosses-neoforge-<版本>+1.21.1.jar` | 21 | NeoForge |

两端均标记 Client & Server。CurseForge 关系中 GeckoLib、AttributeFix 为必需依赖；Curios、JEI、Configured 为可选依赖。
Forge 使用 `remapJar` 的最终输出，NeoForge 使用默认 `jar`，不另行重打包。

配置接口参考：[CurseForge 发布选项](https://modmuss50.github.io/mod-publish-plugin/platforms/curseforge/)与[预演选项](https://modmuss50.github.io/mod-publish-plugin/options/)。
