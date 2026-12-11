# Axtroxx (Forge 1.8.9)

Axtroxx 是一个 Minecraft **1.8.9 Forge** 客户端 mod，基于开源项目 Rise 6.9.5 二次开发。
本仓库是 Forge 技术栈版本（Java 8），构建产物为 `AxtroxxForge-B20.0-forge.1.jar`。

- 模块数量：640
- 版本：B20.0（artifact 后缀 `forge.1`）
- 产物大小：约 86 MB

## 构建

需要 JDK 17 运行 Gradle 7.6.4（产物按 Java 8 字节码输出），依赖已在 `libs/` 与 `gradle/` 中离线提供。

```bash
export JAVA_HOME=/path/to/jdk-17
./gradlew bundleForgeJar --no-daemon
```

产物输出到 `build/libs/AxtroxxForge-B20.0-forge.1.jar`。
构建流程依次执行：编译 → 成员重映射 → 合并 merged MC → 合并 Optifine 接口 → 打包。

## 安装

1. 安装 Minecraft 1.8.9 + 对应版本的 Forge。
2. 把构建出的 jar 放进 `.minecraft/mods/`。
3. 用 Forge 1.8.9 启动游戏。

## 发布

push 后 GitHub Actions（`.github/workflows/build.yml`）会自动构建并跑这条校验；本地也可用 `python3 scripts/check_jar.py` 校验；把 jar 与 `CHANGELOG.md` 放进 `dist/`，执行 `scripts/release.sh` 即可创建/刷新 GitHub Release
（tag `B20.0-forge.1`）。有 gh 时用 `gh auth login`；没有 gh 时设置 `GITHUB_TOKEN` 后执行同一脚本，会走 API 直传。

更多开发细节见 [docs/OVERVIEW.md](docs/OVERVIEW.md)；已移植/跳过模块及原因见 [docs/PORTING_STATUS.md](docs/PORTING_STATUS.md)。

## 目录结构

```
src/main/java/com/alan/clients/
  module/          模块（633 个，注册入口 module/api/manager/ModuleManager.java）
  newevent/        事件系统
  value/           设置项（Boolean/Number/BoundsNumber/Mode/Color/String）
  component/       Rotation / Blink / Notification / Target 等组件
  util/            PacketUtil / ChatUtil / RenderUtil / MoveUtil 等
  anticheat/       内置客户端反检测
  ui/              ClickGUI 与 HUD 编辑
  core/            Forge 专有：ClassTransformer / LoadingPlugin / ForgeHooks
src/main/resources/
  assets/minecraft/axtroxx/  字体与 UI 图片
libs/             离线构建依赖（minecraft-deobf.jar、libraries.jar、patch）
gradle/           离线 Gradle 依赖与映射
MinecraftPatcher.java  给 Minecraft 类注入渲染/钩子补丁
CHANGELOG.md      更新日志（逐轮记录新增模块、修复与审计）
```

## 说明

- 微软登录：`MicrosoftLogin` 不再内置 Azure 客户端密钥，需要运行前提供
  `AXTROXX_MS_CLIENT_SECRET` 环境变量（或 JVM 参数 `-Daxtroxx.msClientSecret=...`）；未提供时微软登录不可用。
- 混淆环境：`libs/minecraft-deobf.jar` 使用本工程的冲突映射，字段名是混淆短名（例如 yaw 为
  `aeg.thePlayer.pl`），写代码前用 `javap` 确认。
- 模块命名：不同来源的同名模块按变体保留，别名为 `模块名 - 来源`（如 `KillMessage - Augustus`）。
- 构建产物（`build/`、`.gradle/`、`run*/`、`logs/`、`dist/`）已在 `.gitignore` 中排除，
  jar 建议通过 GitHub Releases 发布，而不是提交进仓库。
