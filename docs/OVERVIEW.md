# Axtroxx Forge — 项目概览（给接手的 AI / 开发者）

## 这是什么

Axtroxx 是 Minecraft **1.8.9 Forge** 客户端 mod，基于开源项目 Rise 6.9.5 二次开发。
仓库只有 Forge 技术栈（Java 8 字节码，Gradle 7.6.4 构建），产物为 `AxtroxxNova-B<大版本>.<小版本>.jar`（当前版本见 `gradle.properties`）。

- 模块：641 个
- 版本：`AxtroxxNova-B<大版本>.<小版本>`；小版本 0~9，满 10 归 0 且大版本 +1（每轮递增，`scripts/version.py bump`）
- 构建 JDK：17（运行 Gradle）；产物按 Java 8 输出
- 离线依赖：`libs/`、`gradle/` 已内置

## 构建与运行

```bash
export JAVA_HOME=/path/to/jdk-17
./gradlew bundleForgeJar --no-daemon
# 产物：build/libs/$(python3 scripts/version.py jar)
```

安装：Minecraft 1.8.9 + 对应 Forge，把 jar 放进 `.minecraft/mods/`。

发布节奏：每轮只本地构建 + 本地 commit；只有小版本满 10 进新大版本时才 push GitHub、打同名 tag 并发布 Release（`PUSH=1 scripts/publish.sh "msg"` 一键完成，需 gh 登录或 `GITHUB_TOKEN`）。

## 目录

```
src/main/java/com/alan/clients/
  Client.java        # 客户端单例（Client.a）
  module/            # 模块系统（注册入口 module/api/manager/ModuleManager.java）
  newevent/          # 事件系统（Listener / @EventLink / 各类 Event）
  value/             # 设置项 BooleanValue / NumberValue / BoundsNumberValue / ModeValue / StringValue / ColorValue
  component/         # Rotation / Blink / Notification / Target 等
  util/              # PacketUtil / ChatUtil / RenderUtil / MoveUtil ...
  anticheat/         # 内置客户端反检测
  ui/                # ClickGUI 与 HUD 编辑器
  core/              # Forge 专有：ClassTransformer / LoadingPlugin / ForgeHooks
src/main/resources/  # 字体与 UI 图片、mcmod.info
libs/                # minecraft-deobf.jar（本工程的混淆映射）、libraries.jar、patch
gradle/              # 离线 Gradle 依赖与映射
MinecraftPatcher.java# 给 Minecraft 类注入渲染/钩子补丁
scripts/release.sh   # GitHub Release 发布
CHANGELOG.md         # 每轮更新日志
```

## 模块系统

- 模块 = 继承 `Module` 的类 + `@ModuleInfo(aliases={"名称 - 来源"}, category=...)`。
- 唯一注册点：`ModuleManager` 里的 `this.register(X.class, new X())`。
- 设置项是模块字段；`NumberValue` 的 `wo()` 取当前值；`BoundsNumberValue` 的 `wo()/wA()` 是下/上界、`wv()` 是区间随机；`ModeValue` 用 `SubMode` + `setDefault`。
- 生命周期 `onEnable/onDisable`；`Module.setEnabled` 负责监听器注册/注销，启用抛错会回滚。
- 线程：`PacketReceiveEvent/PacketSendEvent` 在 Netty 线程；改玩家/UI/发聊天要走 `MainThreadUtil.run`。

## 事件

`@EventLink public final Listener<XxxEvent> name = event -> {...};`

常用：`PreUpdateEvent`（tick 开头，主线程）、`PreMotionEvent/PostMotionEvent`（发包前后）、`TickEvent`（主菜单也派发，注意判空）、`PacketReceiveEvent/PacketSendEvent`（Netty）、`Render2DEvent/Render3DEvent`、`WorldChangeEvent`、`AttackEvent`、`MoveInputEvent`。

## 混淆映射要点（写代码前用 javap 查 `libs/minecraft-deobf.jar`）

- `aEg` = Minecraft；yaw = `aEg.thePlayer.pl`
- 聊天包 = `net.minecraft.network.play.server.c`（没有 S02PacketChat）
- 实体状态包 = `server.ab`（S19），断开包 = `server.bt`（S40）
- 键位：`gameSettings.cgG`（潜行）、`cgI`（使用）、`cgK`（攻击）
- `GameSettings.isKeyDown` 是物理输入；`KeyBinding.isKeyDown` 读的是被模块污染的 pressed
- 没有 `ItemPickaxe/ItemSpade` 类（用 id）；剑伤害 `ItemSword.getDamageVsEntity()`
- 音效用 `World.playSound(...)`；HUD 模型用 `renderEntityWithPosYaw` + `setAlwaysRenderNameTag`


## 打包与跨平台（务必遵守）

- **发布 jar 必须自带运行期依赖**：MC 1.8.9 不提供 gson≥2.8.6（代码用 `JsonParser.parseString`）、`org.json`、
  `commons-lang3`、`javax.websocket`+Tyrus、`com.ibm.icu`、`org.yaml`；`bundleForgeJar` 已把它们打进 jar。
- **不要打** guava / netty / http / commons-io / authlib —— MC 启动器自带，FML 子优先加载会遮蔽高版本反而搞崩。
- 验证方式：用 **Java 8** 跑隔离 classpath（只给 mod jar + `build/stubs/minecraft-deobf-java8.jar` +
  `build/stubs/libraries-java8.jar`，**不给** `libs/libraries.jar`），确认无项目类缺失。
- 禁止 `System.exit/halt`、`Batik`（Swing SVG）、裸 `Toolkit/Desktop`（用 `ClipboardUtil`，已做 headless 守卫）；
  字体/托盘/浏览器等平台相关调用都必须 `try/catch Throwable` 或判 headless。
- 全局状态（`timer.dzD`、`gameSettings.cfG/thirdPersonView`、`thePlayer.crd/stepHeight`）必须在 onDisable 还原；
  扣留包（heldPackets）必须在 onDisable 先补发再清空。
- 改完必须自审：`git diff` 确认改动真的落盘（批量脚本曾静默失败），再构建 + `check_jar`（8 道门禁）。

## 移植状态

模块按来源保留变体，别名形如 `KillMessage - Augustus`、`PotionEffects - Myau`。
近期新增：SpeedMine、FastUse、TntESP、KillMessage、Model、Line、Spammer、PartySpammer、ExploitFixer、
OldNotification、AquaMessenger、PotionEffects、GoldSpawnTimer。

剩余未移植模块基本需要渲染/混合钩子（Hotbar、MiniMap、ChunkAnimator、SkeletonESP、NoArmorOverlay、
MotionBlur/Shadow/Blur、CustomGlint 等）或外部基建（Raven 的 Profile/ScriptManager、Augustus 的旋转/Timer 引擎）；
`MinecraftPatcher` 只给 `Minecraft.class` 注入固定钩子，新增渲染钩子不在能力范围内。
恶意模块（批量 `/report` 的 AutoReport/Lag）未移植。

## 验证

- 构建后用类加载校验遍历每个 class：当前基准 `ok=5617 / VERIFY_ERR=0 / LINK_ERR=35`（35 个均为外部平台 API）。
- 注册数：`grep -c 'this.register(' ModuleManager.java` = 640。
- GitHub Actions（`.github/workflows/build.yml`）在 push 时自动构建并跑上述校验，首次运行已通过。
- `CHANGELOG.md` 有逐轮记录。

## 新增模块

1. 在 `module/impl/<类别>/` 新建类，`@ModuleInfo` 起唯一别名。
2. `ModuleManager` 加 import + register。
3. 编译 → `bundleForgeJar` → 校验 → 更新 `CHANGELOG.md` → 提交推送。
