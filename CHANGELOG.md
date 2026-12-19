# Axtroxx 更新日志

## 当前快照（2026-12-12，Forge）

| 项 | 值 |
|---|---|
| 版本 | `AxtroxxNova-B35.0`（小版本 0~9，满 10 归 0 且大版本 +1） |
| 注册模块 | 645（Forge；Nova 已冻结在 633） |
| Nova 构建 | `./gradlew compileJava`（JDK21 / Gradle 9.6）通过 |
| Forge 构建 | `./gradlew bundleForgeJar`（JDK17 / Gradle 7.6.4）通过 |
| 产物 | `build/libs/AxtroxxNova-B35.0.jar`（102,060,960 B，含最小运行期依赖） |
| JVM 校验 | Java 8 隔离 classpath（仅 mod jar + MC/Forge 库）加载 ok=8243 / other=0；缺失 35 项全为外部平台 API（launchwrapper/FML/Bukkit/Bungee/Sponge/Velocity），无项目类缺失 |
| 未验证 | 无图形环境，未跑真实 Forge 客户端 / Android(Pojav) / Windows / Linux |

## 2026-12-19 — 大版本汇总（B35.0）

本周期（B34.1–B34.9）主要修账号/网络链路的安全与线程问题，并补了一个移植模块。**当前 645 注册模块、19 道门禁**。

**凭证外泄修复**
- B34.7：`AddCookieScreen` 移除 **access token 明文**、live.com 认证 Cookie 串、DEBUG 打印；`MicrosoftLogin` 移除含 OAuth `code` 的 Location 日志；改正错误 `Accept-Encoding` 头。

**账号/网络线程安全**
- B34.8：`MicrosoftCookieAuth` 的 `setSession`/`addAccount` 走 `MainThreadUtil.run`；`AltManager.accounts` 改 `CopyOnWriteArrayList`。
- B34.9：`AddCrackedScreen` 用户名生成线程改 UI 走主线程；`AddLocaltsScreen` `isPurchasing` 主线程占位消除重复下单竞态。
- B34.7：`AddCookieScreen`/`AddSessionIDScreen` 后台线程切界面回主线程，`text_to_render`/`cookie_string`/`statusMessage` 改 volatile。

**功能/健壮性**
- B34.1：13 处 `openConnection()` 补 connect 5s / read 8s 超时（账号、皮肤、HTTP 工具、Script 下载、SignatureCheck）。
- B34.2：IRC 服务端 `product` 字段越界索引 `VantageClient.values()` 导致消息丢失。
- B34.3：WatchdogSpeed/WatchdogBypass/WatchdogDisabler 静态标志关闭不复位（跨模块泄露）。
- B34.4：清理 5 处 `ChatUtil.b` 裸数字调试输出。
- B34.5：2 条玩法提示被 `ChatUtil.c` 空实现吞掉，改 `ChatUtil.b`。
- 验证：`check_jar` 645 注册 / 0 缺失，19 道门禁全 0；Java 8 隔离 classpath `ok=8245 / other=0`。

**B34.1 – B34.9 移植**
- B34.6：**Duels Stats（RavenB4）** → `DuelsStatsRavenB4`：决斗开局查对手 plancke 战绩（7 种模式、威胁等级、可发队伍聊天）；参考源 `get()` 是空桩，补了带超时的 HTTP 实现与守护线程抓取。模块数 644 → **645**。

## 2026-12-19 — 修复：AddCrackedScreen 后台线程改 UI + Localts 重复下单竞态（B34.9）

- `AddCrackedScreen` 的随机用户名生成线程（`Account generation thread`）从网络拉到名字后直接 `usernameBox.bW(s)` 改 TextBox 文本，属于跨线程改渲染线程控件。改为 `MainThreadUtil.run(() -> usernameBox.bW(s))`。
- `AddLocaltsScreen` 购买入口的主线程先检查 `isPurchasing`，但置 true 是在随后启动的 daemon 线程里做的——两次快速点击都能通过检查并各自起线程，导致重复下单/重复扣款。改为在主线程先 `isPurchasing = true` 占位再启动线程（daemon 内 finally 仍负责复位）。

**验证**

- Java 8 隔离 classpath：`ok=8245 / missing=35 / other=0`；`check_jar` 645 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 修复：Localts 订单自动登录跨线程改会话/账号列表（B34.8）

`AddLocaltsScreen` 的 `openDelivery` 在 Localts 守护线程（"Localts latest order thread"）里调用 `MicrosoftCookieAuth.a(...)`，后者直接做了三件只能在主线程做的事：

- `Minecraft.getMinecraft().setSession(new Session(...))` —— 跨线程切会话；
- `AccountManagerScreen.addAccount(...)` —— 跨线程改账号列表并触发保存；
- 遍历 `AltManager.getAccounts()`（普通 `ArrayList`），同时主线程可能在增删账号 → 并发 `ConcurrentModificationException`。

修复：`MicrosoftCookieAuth` 里 `setSession` 与 `addAccount` 包 `MainThreadUtil.run` 回主线程（网络请求仍留在后台，不影响界面）；`AltManager.accounts` 改为 `CopyOnWriteArrayList`（兼容现有 clear/add/迭代写法），后台遍历不再与主线程写冲突。

**验证**

- Java 8 隔离 classpath：`ok=8245 / missing=35 / other=0`；`check_jar` 645 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 修复：账号登录界面凭证打印与后台线程切界面（B34.7）

**凭证泄露到控制台（严重）**

- `AddCookieScreen` 登录成功时 `System.out.println("Name: ..., AccessToken: " + e.access_token)` 把 **Minecraft access token 明文**打进日志；还有 `System.out.println(stringbuilder1)` 把从 cookie 文件提取出的 **live.com 认证 Cookie 串**打印出来；格式异常行还打印了原始 cookie 行。
- `MicrosoftLogin.extractRefreshTokenFromCookies` 的 `[DEBUG]` 打印把 OAuth 重定向 Location 前 80 字符打进日志（URL 里含 `code=` 授权码）。
- 以上全部移除；`AddCookieScreen` 请求头里写错的 `Accept-Encoding: <脏话>` 改为标准 `identity`。

**后台线程直接操作 GUI**

- `AddCookieScreen` 登录线程成功后直接 `AccountManagerScreen.addAccount(...)` + `displayGuiScreen(...)`；文件选择线程直接改 `TextBox` 文本与状态字符串。
- `AddSessionIDScreen` 登录线程结束后直接 `CANCEL.run()` → `displayGuiScreen`。
- 以上统一走 `MainThreadUtil.run` 回主线程；`text_to_render` / `cookie_string` / `statusMessage` 改 `volatile`（后台线程写、渲染线程读）。

**验证**

- Java 8 隔离 classpath：`ok=8245 / missing=35 / other=0`；`check_jar` 645 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 移植：Duels Stats（RavenB4）+ 模块数 645（B34.6）

**新模块 `DuelsStatsRavenB4`（PLAYER）**

Hypixel 决斗开局收到 "  Opponent: xxx" 聊天行时，抓 `plancke.io` 上该对手对应模式的胜负场，聊天栏显示 `Wins / Losses / WLR`（含缓存时间），可选附带威胁等级评估（VERY LOW→VERY HIGH）和发送队伍聊天。支持 Overall / Bridge / Classic / OP / SkyWars / Sumo / UHC 七种模式。移植自 RavenB4 `DuelsStatsModule`。

**实现要点 / 相对原实现的修正**

- 参考源的 `get()` 是空桩（返回 `""`），这里用 `HttpURLConnection` 完整实现，带 connect 5s / read 8s 超时 + 单次响应码校验。
- 抓取放在守护线程 `Axtroxx-DuelsStats`（原源用 `newCachedThreadPool()` 非守护池），结果经 `ChatUtil` 自动回主线程显示；`/pc` 发包在主线程 `PreMotionEvent` 发。
- 缓存与 `pendingPartyMessage` 用 `ConcurrentHashMap`/`volatile`，避免 Netty/后台线程与主线程竞争。
- 解析失败/网络异常统一返回错误，不把异常抛到线程池外。

**验证**

- Java 8 隔离 classpath：`ok=8245 / missing=35 / other=0`；`check_jar` **645** 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 修复：2 条玩法提示被 ChatUtil.c 空实现吞掉（B34.5）

`ChatUtil.c` 在当前构建里是空实现（用于屏蔽各模块的调试输出），但有两处把**给玩家的用法提示**误写成了 `.c`，玩家开启/关闭模块时永远看不到：

- `KillAura.onDisable`（Watchdog 1.8 Autoblock 分支）："for Autoblock to work best keep Killaura enabled unless it's necessary to turn off"；
- `WatchdogPredictionFullBlockPhase.onEnable`："collide with a block and wait until the server clips you down"。

两处改为 `ChatUtil.b`（各只触发一次，不会刷屏）。其余 50+ 处 `ChatUtil.c` 均为调试数字/状态日志（`tickCounter`、`motionY`、`"dispatched"` 等），保持空实现静默。

**验证**

- Java 8 隔离 classpath：`ok=8243 / missing=35 / other=0`；`check_jar` 644 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 清理：5 处残留调试输出打裸数字到聊天栏（B34.4）

`ChatUtil.b` 会直接以客户端前缀打印到玩家聊天栏。5 处模块把调试数值写成了 `ChatUtil.b(...)`，每跳/关闭模块都会在聊天里刷一行裸数字（`ChatUtil.c` 已是空实现、`ChatUtil.d` 也有前缀，这几处却是 `b`）：

- `VulcanLongJump`：`case 40` / `case 62` 各 `ChatUtil.b(aEg.thePlayer.motionY)`，每次跳跃弹两个浮点数；
- `WatchdogLongJump`：tR==1 时 `ChatUtil.b(MoveUtil.speed())`；
- `Watchdog6TickSpeed.onDisable`：`ChatUtil.b(aEg.thePlayer.ae)`（关闭时打一个数字）；
- `Watchdog2LongJump.onDisable`：`ChatUtil.b(aEg.thePlayer.ae, new Object[0])`。

全部移除。核对 `ChatUtil.b` 其余调用：`AxtroxxBalanceTimerAbuseDisabler` 的 `Balance:` 有 `display` 开关控制、`FlagDetector`/`StrongholdFinder` 等为功能提示，保留。

**验证**

- Java 8 隔离 classpath：`ok=8243 / missing=35 / other=0`；`check_jar` 644 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 修复：3 个模块的静态标志关闭时不复位（B34.3）

`public static` 标志被其它模块跨模块读取，模块半路关闭时停在旧值会一直影响别的模块：

- `WatchdogSpeed`：`damageBoostEnabled` / `damageStrafeEnabled` 只在 `PreMotionEvent` 里按设置覆写，`onDisable` 不复位；`WatchdogVelocity` / `VulcanVelocity` 读这两个标志决定击退处理。关闭 WatchdogSpeed 后若停在 `true`，速度模块会一直按 damageBoost 分支走。`pendingToggle` 同理。三个标志在 `onDisable` 清 false。
- `WatchdogBypass`：`inventoryClicking` 被 `WatchdogSpeed` 跨模块读取（判断“是否正在点背包”）。开着背包点击时切换/关闭模块，`inventoryClicking` 永远停在 `true`，WatchdogSpeed 一直当成背包打开状态。`onDisable` 补清 `inventoryClicking` / `chestOpenConfirmed`。
- `WatchdogDisabler`：`onDisable` 是个空的 `if (this.motionTicks != 1) {}`，`jumpExploitActive` / `shouldJump` / `sentPlacement` / 计数都不复位，半路关闭后重开状态错乱。全部清零。

同批扫出的其余静态字段（`SQRT3/5`、`cachedOpacity`、`moveTicks` 等）确认为常量或已在别处复位，不动。

**验证**

- Java 8 隔离 classpath：`ok=8243 / missing=35 / other=0`；`check_jar` 644 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 修复：IRC 服务端 product 字段越界导致消息丢失（B34.2）

`S2CPacketChatMessage` 的 `product` 字段来自后端 JSON（`json.getInt("b")`），没有任何范围校验。`IRC` 模块的 `BackendS2CEvent` 监听器直接 `VantageClient.values()[b2.getProduct()]` 取下标：

- `product` 为负数或 ≥ 4（枚举只有 AXTROXX/WEED/PRESTIGE/MONSOON）时抛 `ArrayIndexOutOfBoundsException`；
- 异常被 EventBus 的 per-listener try/catch 兜住，但这条 IRC 消息就整条丢掉（表现为偶尔收不到聊天）。

改为先判断 `0 <= product < values.length`，越界回退到 `VantageClient.AXTROXX`，消息正常显示。全仓其余 `values()[` 下标均已无此类外部数据索引。

**验证**

- Java 8 隔离 classpath：`ok=8243 / missing=35 / other=0`；`check_jar` 644 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 修复：13 处网络请求缺超时会永久阻塞线程（B34.1）

`HttpURLConnection`/`HttpsURLConnection` 默认 connect/read timeout 都是 **0（无限等待）**。域名被墙/丢包/对端不响应时，调用线程会一直卡在连接或读取上：

- 账号界面（`AddCookieScreen` 3 处）是 daemon 线程，但界面会一直停在“加载中”；
- `MicrosoftLogin` / `MicrosoftCookieAuth` / `DynamicAccountApi` / `UsernameGenerator` / `SkinUtil` 的登录/换肤请求失败后无法进入错误分支；
- `NetworkUtil.requestLine` / `NetworkUtil.aY` / `Browser.postExternal` / `Browser.getBearerResponse` 是所有 HTTP 工具函数的入口，卡住会连带阻塞调用方；
- `Script` 远程下载、`SignatureCheck` 启动校验（`URL.openStream()` 同样无超时）此前只修了守护线程，线程仍会永远滞留。

统一补 `setConnectTimeout(5000)` + `setReadTimeout(8000)`（`SignatureCheck` 改为先 `openConnection()` 设置再 `getInputStream()`）。修复后全仓再无裸 `openConnection()`；Spotify 模块原有 4000/6000 超时保持不变。

**验证**

- Java 8 隔离 classpath：`ok=8243 / missing=35 / other=0`；`check_jar` 644 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 修复：血条百分比除零 + 大版本汇总（B34.0）

**3 处 `getMaxHealth()` 除零**

服务端插件可以把实体最大生命改成 0（或极小的值），直接用 `getHealth() / getMaxHealth()` 会得到 `Infinity`/`NaN`：

- `WatchdogTPAura` 的 Render2D HUD 百分比：`f2 / f3 * 100`，`f3` 无下限。改为 `Math.max(0.1F, getMaxHealth())`。
- `M2DESP` 血条两处：`Health` 模式的 HSB 色相 `f2 / getMaxHealth() / 3.0f` 与进度 `f2 / getMaxHealth()`。同样夹下限。

同批核对 `VisionHud`/`HealthExhibition`/`PointerESPAirClient`/`TargetHUDBased`/`IndicatorsBase` 等其余血条已自带下限保护，无缺口。

**B33.1 – B33.9 本大版本周期汇总**

- **移植**：Sumo Fences（RavenB4，B33.2）、Local Lightning（RavenB4 Weather 闪电部分，B33.3）、Shaders（RavenB4，B33.8）→ 模块数 641 → 644。
- **清理**：删除从未在 `ComponentManager` 注册的 `EntityPositionComponent`/`EntityPositionPacket`/`EntityPositionSnapshot` 死代码簇（B33.1）。
- **并发/线程**：UserLookupComponent 跨线程 pending + 字符串引用比较（B33.6）；AntiBotAugustus 7 个 HashSet 跨线程写（B33.7）；ServerFinder 并发写 ArrayList/done 非 volatile/重复收尾/跨线程改 GUI/线程数 clamp（B33.0）。
- **性能**：Extinguish 每 tick 全量扫描火方块改 3 tick 节流（B33.5）。
- **功能 bug**：BedNuker 挖不动外壳卡死（B33.4）；BreadCrumbs/JumpCircles/MoveCircles 切服残留旧世界轨迹（B33.9）；3 处血条除零（B34.0）。
- **门禁**：新增 `unregistered_components`（B33.1）与 `netty_plain_collections`（B33.7）→ 共 **19 道**。
- **构建工具**：新增 `scripts/clean_artifacts.sh` 每轮清理只留最新版产物；`VerifyIso2` 验证器源码入库（`scripts/VerifyIso2.java`）。

**验证**

- Java 8 隔离 classpath：`ok=8243 / missing=35 / other=0`；`check_jar` 644 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 修复：3 个渲染模块切服后残留旧世界轨迹（B33.9）

`BreadCrumbs`、`JumpCircles`、`MoveCirclesAugustus` 都把世界里生成的位置/圆环存进列表并按时间或半径慢慢淘汰，但**都没有监听 `WorldChangeEvent`**。切服/换世界后列表里仍是旧世界坐标，会直接画在新世界原地：

- `BreadCrumbs` 默认 15 秒（可调到 150 秒）才过期，最明显；
- `JumpCircles` 要等半径涨到 2 才移除（每秒只涨 0.004），且 `wasAirborne` 也会跨世界残留导致落地误触发一圈；
- `MoveCirclesAugustus` 虽然 0.5–1.5 秒就过期，切服瞬间仍会闪一下旧位置。

三个模块各补一个 `WorldChangeEvent` 监听器清空列表（`JumpCircles` 同时复位 `wasAirborne`，`MoveCirclesAugustus` 复位 `ticksSinceLast`）。同批核对的其余 17 个带集合的渲染模块都已有每帧重建/按世界缓存校验或过短生命期，无需改。

**验证**

- Java 8 隔离 classpath：`ok=8243 / missing=35 / other=0`；`check_jar` 644 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 移植：Shaders（RavenB4）+ 模块数 644（B33.8）

**新模块 `ShadersRavenB4`（RENDER）**

在客户端可选的"Super Secret Settings"原版光影列表里指定一个预设并强制生效（原版只能按 F4 循环切换）。预设名从 `EntityRenderer.shaderResourceLocations` 动态读出（如 NOTCH / FXAA / ART / BUMPY / BLOBS / OUTLINE / PHOSPHOR / DESATURATE / SPIDER...），下拉选择；关闭时调用 `stopUseShader()` 恢复。

**实现要点**

- 运行时 `EntityRenderer` 被 merged-mc 换成 SRG 名：`shaderIndex`（`field_147713_ae`）、`shaderResourceLocations`（`field_147712_ad`）、`loadShader`（`func_175069_a`）走反射，优先 SRG 名、回退 MCP 名；三个名字均已确认存在于 merged EntityRenderer.bin。
- GPU 不支持光影（`OpenGlHelper.shadersSupported == false`）时 `onEnable` 提示并自关，与原实现一致。
- 只在主线程 `PreUpdateEvent` 里检查/切换 shader，反射失败只报一次，不擅自关闭模块。

**同时确认（非缺陷，避免误改）**

- 反汇编 merged `EntityRenderer.func_175068_a`：`Render3DEvent` 在 `func_78476_b`（renderHand）之后派发，`Render2DEvent` 更晚。所以 `ScaffoldBob` 没法通过现有事件改 `renderArmPitch`（每帧渲染前会被 `updateCameraAndRender` 重置），上轮放弃它是对的。
- `StopWatch.T(x)` 语义为"距上次 aX() 是否 ≥ x"，调用方用法正确。

**验证**

- Java 8 隔离 classpath：`ok=8243 / missing=35 / other=0`；`check_jar` **644** 注册 / 0 缺失，19 道门禁全 0。

## 2026-12-19 — 修复：AntiBotAugustus 集合跨线程写 + 新增门禁 19（B33.7）

`AntiBotAugustus` 的 7 个判定集合（`bots`/`temporaryBots`/`grounded`/`swung`/`soundPlayers`/`heldItems`/`armored`）都是普通 `HashSet`，但：

- `PacketReceiveEvent` 监听器在 **Netty 线程**往 `soundPlayers` 里 `add`，收到 `S07PacketRespawn` 时还直接 `clear()` 全部集合；
- 主线程 `PreUpdateEvent` 每 5 tick 遍历、`add`/`removeIf` 这些集合；
- 静态 `isBot()` 还会被 KillAura 等模块从任意线程 `contains`。

并发读写普通 `HashSet` 会抛 `ConcurrentModificationException`，重则把桶链表写坏。全部改为 `ConcurrentHashMap.newKeySet()`；Netty 线程里的 `getClosestPlayer`（遍历 `playerEntities`）与 `clear()` 也改走 `MainThreadUtil.run` 回主线程执行。

**新增门禁 19：`netty_plain_collections`**

扫描 `module/impl` 与 `component/impl`：收包监听器块体内若直接 `add/put/remove/clear/removeIf` 非并发集合字段（声明未含 `Concurrent`/`synchronized` 且未包 `MainThreadUtil.run`）即报错。负向测试：注入临时模块能命中并 `exit=1`，移除后归零。首跑全 0（另 3 个候选字段确认初始化本就是并发集合）。

**验证**

- Java 8 隔离 classpath：`ok=8242 / missing=35 / other=0`；`check_jar` 643 注册 / 0 缺失，**19 道门禁**全 0。

## 2026-12-19 — 修复：UserLookupComponent 跨线程写与字符串引用比较（B33.6）

`UserLookupComponent` 的玩家名查询队列有三个真实缺陷：

- `aZ()`（主线程 TickEvent 调用）在发包后把 `pending` 重置成 `new ArrayList<>()`，但收包监听器在 **Netty 线程**仍会往 `pending` 里 `add`（`c()` 的 else 分支）。原来的 `CopyOnWriteArrayList` 被换成普通 `ArrayList` 后，跨线程读写不再安全。重置仍用 `CopyOnWriteArrayList`，并在 `aZ()` 里取快照引用后再遍历/替换。
- `pending.get(0) != ""` 是字符串**引用比较**（恒为真，空串判定的意图完全失效）。改为 `!snapshot.get(0).isEmpty()`。
- `dc`/`known`/`pending` 均会在主线程（切服/清队列）重新赋值、被 Netty 线程读取，字段缺 `volatile`，可能读到旧引用。三个字段补 `volatile`。

**验证**

- Java 8 隔离 classpath：`ok=8242 / missing=35 / other=0`；`check_jar` 643 注册 / 0 缺失，18 道门禁全 0。

## 2026-12-19 — 性能修复：Extinguish 每 tick 全量扫描火方块（B33.5）

`Extinguish`（FDPClient 移植）在 `PreUpdateEvent`（每 tick）里做 3 层嵌套循环扫描周围火方块：`range` 默认 4.5 会被取整成半径 5，即 11³ = 1331 次 `getBlockState` 每 tick，`range` 拉到 6 时 15³ = 3375 次；全量重扫没有任何节流，开着模块常驻掉帧。

- 改为每 3 tick 重扫一次（`scanTicks++ % 3 == 0`），ESP 渲染与拆火逻辑共用同一份 `fireBlocks` 结果，拆火延迟判定（`lastBreak`）仍每 tick 检查，不影响实际拆火速度。
- `onDisable` 同步重置 `scanTicks`。
- 同时核对同类扫描模块：`BedDefenderAirClient` 已有 `% 5` 节流、`BedBreakerBase` `% 10`、`BedESPBase` `% 100`、`BlockESPAugustus` 有 `scanDelay` 可配，均无此问题。

**其它**

- `VerifyIso2` 验证器源码存入 `scripts/VerifyIso2.java`（原来只存在 `/tmp`，系统清理后会丢失）。

**验证**

- Java 8 隔离 classpath：`ok=8242 / missing=35 / other=0`；`check_jar` 643 注册 / 0 缺失，18 道门禁全 0。

## 2026-12-13 — 修复：BedNuker 挖不动外壳时卡死（B33.4）

`BedNuker - Myau` 在 `Surroundings` 开启时会先挖床外围的实心方块。原实现有两个缺陷会让它永远拆不掉被围住的床：

- `hasProperTool` 只判断背包里有没有**任意** `ItemTool`，不判断该工具能否采下目标方块。只带铲子挖石头外壳时，判定恒为 `true`，模块会一直尝试挖一个永远挖不动的方块，床永远暴露不出来。改为 `stack.canHarvestBlock(block)`，必须是对应工具才算数。
- 即便工具判定为真，方块硬度太高（黑曜石等）也可能长时间挖不动。补一个 3 秒超时兜底：同一个外壳方块连续挖超过 3 秒仍未破坏，就放弃外壳直接挖床本体，避免整局卡在挖外壳上。

顺带把 `tickCounter` 等从未参与判定的死状态纳入 `resetBreaking` 统一清理，避免切世界/关闭后残留。

**验证**

- Java 8 隔离 classpath：`ok=8242 / other=0`；`check_jar` 643 注册 / 0 缺失，18 道门禁全 0。

## 2026-12-13 — 移植：Local Lightning（RavenB4 Weather 的闪电部分）+ 模块数 643（B33.3）

**新模块 `LocalLightningRavenB4`（RENDER）**

在客户端本地世界里随机生成闪电特效（纯视觉，服务器与其他玩家看不到，也不产生伤害/点燃）。频率可调（Uncommon/Common/Frequent/Intense/Chaotic）。移植自 RavenB4 `WeatherModule` 的闪电部分——其时间与下雨功能本客户端 `Ambience` 已覆盖，故只补"本地打雷"这一独有功能，避免重复。

**实现要点**

- 反射读 `World` 的 SRG 字段（`field_72993_I`=activeChunkSet，`field_73005_l`=updateLCG）：运行时类被 merged-mc 替换成 SRG 名，MCP 名在混淆环境不存在。已确认两个字段名都存在于 `axtroxx/merged-mc/.../World.bin`。
- 反射失败（不同版本映射）时只报一次并停止尝试，**不擅自关闭用户模块**（原 Raven 实现静默吞异常）。
- 只在 `PreMotionEvent`（主线程）里写世界，不跨线程。

**验证**

- Java 8 隔离 classpath：`ok=8242 / other=0`；`check_jar` 643 注册 / 0 缺失，18 道门禁全 0。

## 2026-12-13 — 移植：Sumo Fences（RavenB4）+ 模块数 642（B33.2）

**新模块 `SumoFencesRavenB4`（PLAYER）**

Hypixel Sumo 决斗里，场地边缘的围栏被服务器隐藏（客户端看到空气），掉出场地即判负。本模块在本地把围栏方块补回客户端世界，可配置层数与材质（橡木栅栏/树叶/玻璃/屏障），并在站在围栏上误点左右键时拦截点击，避免把自己脚下的方块打掉。移植自 RavenB4 的 `SumoFencesModule`。

**相对原实现的修正（移植时一并修掉）**

- 原实现用 `new Timer()`（非守护线程）每 500ms 在后台线程直接写 `theWorld`：Minecraft 的 `World.setBlockState` 非线程安全，且退出时线程残留。改为在主线程 `PreMotionEvent` 里 500ms 节流执行，彻底不起线程。
- 原 `onDisable` 不判 `theWorld`，在主菜单关闭会 NPE。补判空。
- 原 `onDisable` 会把该位置所有等于目标状态的方块都删掉（含服务器本来就在的真实围栏）。改为只删除本模块自己写入过的坐标（`placed` 集合），切世界时清空。
- 判定当前是否在 Sumo 复用 `ServerUtil.vu()`（侧边栏文本）与 `ServerUtil.vm()`（是否 Hypixel），不重复造轮子。

**验证**

- Java 8 隔离 classpath：`ok=8241 / other=0`；`check_jar` 642 注册 / 0 缺失，18 道门禁全 0。

## 2026-12-13 — 清理：删除从未注册的死组件 + 新增门禁 18（B33.1）

- `EntityPositionComponent` 自 B20.0 起就没有在 `ComponentManager.init()` 里注册，全项目也没有任何地方引用它。它的 `PacketReceiveEvent` 监听器永远不派发，是一整块死代码（位置追踪功能实际由 `BackTrackBase` 自己实现）。
- 其配套的 `EntityPositionPacket`（7 种收包映射）与 `EntityPositionSnapshot` 也只被它引用，一并删除。
- 新增门禁 18 `unregistered_components`：`component/impl` 下所有 `extends *Component` 的非抽象类必须在 `ComponentManager` 中 `new` 出来，否则报错。ESP 渲染子类与工具类不受影响。负向测试：注入一个未注册组件能命中并 `exit=1`，移除后归零。
- Java 8 隔离 classpath：`ok=8240 / other=0`（比上轮少 3，正是删掉的三个类）；`check_jar` 641 注册 / 0 缺失，18 道门禁全 0。

## 2026-12-13 — 修复：ServerFinder 并发缺陷 + 大版本汇总（B33.0）

**ServerFinder（多人游戏 → 扫描服务器）多处并发缺陷**

- `servers` 是普通 `ArrayList`，被线程池里最多 N 个线程同时 `add`，同时主线程遍历 → 并发写 ArrayList 会丢元素、数组扩容时可能抛 `ArrayIndexOutOfBoundsException`。改为 `Collections.synchronizedList`，收尾时在锁内快照。
- `done` 非 `volatile`，工作线程读不到主线程的停止标记，停止后仍会继续扫描。
- `stop()` 由多个工作线程并发触发（每个线程扫完最后一个端口都会调），会重复写服务器列表、重复 `saveServerList()`。改为 `AtomicBoolean` 抢占，只收尾一次。
- `stop()` 在工作线程里直接改 GUI 按钮文字和 `GuiMultiplayer.savedServerList` → 跨线程改 GUI，改为 `MainThreadUtil.run` 回主线程。
- 线程数输入 `0` 会让 `newFixedThreadPool` 直接抛 `IllegalArgumentException`（整个扫描崩），`9999` 会创建近万线程。clamp 到 1..64。
- 线程池从不 shutdown，停止扫描后线程一直挂着。`stop()` 里 `shutdownNow()`，并对已关闭池的 `execute` 捕获 `RejectedExecutionException`。

**B32.1 – B32.9 汇总（本大版本周期修复）**

- B32.9：4 处后台线程（签名校验、远程脚本下载、脚本 API 线程、披风下载）改守护线程；`check_jar` 第 11–16 道门禁纳入退出码；新增门禁 17 `non_daemon_threads`。
- B32.8 / B32.7：Scaffold 准星判定与 telly 角度计算的空指针。
- B32.6：6 个 TargetInfo 模式血条除零。
- 其余轮次：配置保存/模式丢失、除零、Look 向量镜像、鼠标键号、C09 切槽发包、Blink 扣包释放、线程可见性、i18n 键补全等。

**验证**

- Java 8 隔离 classpath：`ok=8243 / other=0`（missing=35 全为外部平台 API）。
- `check_jar`：641 注册 / 0 缺失，17 道门禁全 0。

## 2026-12-13 — 修复：4 处后台线程未设守护 + 门禁 11-16 不参与退出码（B32.9）

**非守护线程（关游戏后 java 进程退不出去）**

Minecraft 1.8.9 退出不走 `System.exit`，只要还有一个非守护线程活着，JVM 就挂在那里。以下 4 处在网络卡住时会一直阻塞：

- `SignatureCheck`：客户端初始化时拉 GitHub 签名列表，`URL.openStream()` 无超时，非守护 → 关游戏进程不退。改 `ThreadUtil.daemonThread("Axtroxx-SignatureCheck", ...)`。
- `Script` 命令的远程脚本下载（明文 HTTP 到裸 IP）：同样改守护线程 `Axtroxx-ScriptDownload`。
- `AxtroxxAPI.thread()`：脚本通过 API 起的线程可能是死循环，非守护 → 退不出去。改守护 `Axtroxx-ScriptThread`。
- `CapeComponent.loadTextures()`：每个披风 URL 一个下载线程，全部非守护。改守护 `Axtroxx-CapeDownload`。

`ThreadUtil` 新增统一入口 `daemonThread(name, runnable)`，`daemon(name)` 的 ThreadFactory 复用它。

**门禁修复（真实问题）**

`check_jar.py` 的第 11-16 道门禁（`mode_no_tostring`/`enable_player_deref`/`static_visibility`/`desc_mismatch`/`gl_unbalanced`/`gl_state_leak`）此前**只打印、不参与退出码**，即使报错也返回 0，等于没设门禁。现在全部纳入失败判定。

**新增门禁 17：`non_daemon_threads`**

扫描 `src/main/java` 下所有 `new Thread(`，若其后 2000 字符窗口内既无 `setDaemon` 也无 `ThreadUtil.daemonThread` 则报错。负向测试：注入一个裸 `new Thread(...).start()` 能命中并 `exit=1`，移除后归零。

**验证**

- Java 8 隔离 classpath：`ok=8243 / other=0`（missing=35 全为外部平台 API）。
- `check_jar`：641 注册 / 0 缺失，17 道门禁全 0。

## 2026-12-13 — 修复：Scaffold 准星判定空指针（B32.8）

- `Scaffold` 的 Normal 模式在 `readyToPlace` 分支里直接读 `aEg.objectMouseOver.sideHit` / `getBlockPos()`，没判 `objectMouseOver` 为空。`readyToPlace` 与 `getMouseOver` 的刷新不同步时（窗口恢复、切服瞬间）会 NPE，Scaffold 当 tick 直接失效。
- 补 `objectMouseOver != null` 判断。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 修复：Scaffold 旋转计算空指针（B32.7）

- `Scaffold.D(int)`（计算 watchdog telly 的候选水平角）直接读 `this.targetBlock.yCoord`，但调用方只检查了 `readyToPlace` 与 `enumFacing`；目标方块在切面/刚放完时会短暂为 null，存在 NPE。
- 补 `targetBlock != null` 前置判断。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 修复：TargetInfo 血条除零（B32.6）

- 6 个 `TargetInfo` 模式（`Godly`/`BMS`/`Wurst`/`Compact`/`Exhibition`/`CreidaModern`，共 7 处）用 `maxHealth` 直接做除数：被服务的插件把实体最大生命降到 0 时，血条/血量动画会得到 `Infinity`/`NaN`，血条直接消失。
- 统一改为 `Math.max(0.1F, maxHealth)`，与已有的 `ModernTargetInfo` 保持一致。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 修复：.chat 别名吞消息首字母（B32.5）

- `Say` 命令用 `String.join(" ", args).substring(3)` 剥前缀：命令名 `say` 恰好 3 字符没问题，但它的别名是 **`chat`（4 字符）**，`.chat hello` 实际发出的是 `t hello`——首字母被吞。
- 改为跳过 `args[0]`（命令名本身）再拼接，别名长度无关。
- 顺带核对了其他命令实现，无同类"按固定长度切前缀"的写法。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 修复：RenderUtil.E 空目标致 NPE（B32.4）

- `KillAura.getAttackDelay()` 在 "1.9+ / 1.9+ With 1.8 Animations" 模式下会调用 `RenderUtil.E(this.jE)` 来做挥动画；而调用方 `isAttackReady()` 是**先调 getAttackDelay 再判 `jE != null`**，目标为空时仍会以 null 走进 `RenderUtil.E`。玩家正在下落（`fallDistance > 0`）时 `onCriticalHit(null)` 直接 NPE。
- 在 `RenderUtil.E` 里给 `onCriticalHit` 补 `living != null` 判断（挥动画部分对空目标无害，保持）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 修复：Indicators 血条除零（B32.3）

- `IndicatorsBase` 的头顶血条按 `health / getMaxHealth()` 计算宽度，但没防空：个别自定义实体 `getMaxHealth()` 为 0 时除零得到 NaN，宽度为 NaN 后整条血条消失（个别情况下会让同一批绘制错位）。
- 补 `maxHealth <= 0 ? 0 : 比例`，`VisionHud` 已有同样的守卫，保持一致。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 修复：AutoClicker 抖动除零（B32.2）

- `AutoClicker` 的 jitter 用 `Minecraft.getDebugFPS()` 做除数。`debugFPS` 每 1 秒才刷新，进服第一秒仍是 0 → 除零算出 `Infinity`，直接写进 `EntityRenderer.bIp/bIq`（摄像机偏移），后续矩阵运算会得到 NaN，画面可能整体扭曲。
- 改为 `Math.max(1, fps)` 兜底。
- 顺带核对了其余 `getDebugFPS()` 使用点：`RotationUtil` 已有 `Math.max(1, ...)`；`Performance`/`Debugger`/`VisionHud`/`FPSCounter`/`WaterMark` 只做显示或阈值比较，不参与除法。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 优化：药水时间与 Spotify 进度每帧格式化（B32.1）

- `PotionHUDBase` 每个生效药水的剩余时间原先每帧 `String.format`；duration 只在每 tick 变化，改为按 duration（tick）缓存格式化结果，切换世界时清空。
- `Spotify` 的进度/总长显示只精确到秒，但每帧都对毫秒值 `String.format`；改为按"秒号"缓存，秒不变就复用。
- 顺带复核了剩余 Render2D 的 `String.format`：`Clock`/`Memory`/`PlayTime` 已有时间缓存，`CompassHUD`/`BreakIndicator`/`Hunger`/`TargetHUD`/`BridgeInfo` 已有键缓存。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 汇总 B31.1–B31.9（B32.0，大版本）

本轮大版本汇总 B31.1–B31.9，主线是"配置能存住、槽位能同步、渲染不串状态"：

- 配置：颜色通道夹到 0..255（B31.1）；`StringValue`/`DragValue` 为 null 时不再让整份保存失败（B31.2）。
- 生命周期：`VPN Status` 不再在 `onEnable` 里递归 `toggle()`（B31.3）。
- **切槽不发 C09**：`ThrowableAura`（B30.1）、`WatchdogFlight` 与两个 FireBall LongJump、`ScaffoldBase` 关闭还原，全部补同步，否则服务端按旧槽校验、物品用不出来。
- 性能：`BloxdFlight`/`WatchdogJumpSprint` 每 tick 的 `new Random()` 改进、`Chat` 每帧背景色提为常量、`Sprint` 重复扫剑槽（B31.5/B31.7/B31.8）。
- 门禁从十四道扩到**十六道**：新增 `gl_unbalanced`（矩阵栈配平）、`gl_state_leak`（disable 状态必须复位/有 pushAttrib 保护），均做负向测试。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 修复：WatchdogFlight 切槽不发 C09（B31.9）

- `WatchdogFlight` 的烟花飞行会把 `currentItem` 切到烟花槽、发射后再切回，但**全程不发 C09**：服务端仍按旧槽校验紧接着的 C08 放烟花请求，烟花实际放不出来；`onDisable` 里还先写 `startSlot` 又被 `previousSlot` 覆盖，逻辑冗余。
- 三处（切到烟花槽、stage 2 切回、`onDisable` 还原）都补 `syncCurrentPlayItem()`；`onDisable` 合并为一次还原（优先 `previousSlot`，没有则 `startSlot`）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 优化：Sprint 重复扫描剑槽（B31.8）

- `Sprint` 的 Watchdog Prediction 分支里 `SlotUtil.vy()` 被调用两次（一次判空、一次赋值），每次都遍历 9 个背包格；缓存成局部变量，保证判空与赋值用的是同一个结果。
- 顺带核对了其余 `currentItem = xxxSlot` 赋值：`AutoWeapon`/`AutoSwap`/`AutoEnderPearl`/`CombatPearl` 等均在赋值前判过 `slot != -1`。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 优化：Chat 每帧背景色分配（B31.7）

- `Chat` 的非主题背景色 `new Color(0,0,0,130)` 原来写在每帧渲染的 lambda 里，每帧新建一个对象；提为 `static final` 常量复用。
- 顺带复核了：`getHeldItem()` 的 20 余处链式解引用（均在 `isUsingItem()` 语义内或已有前置空判）、`PacketSendEvent`/`PacketReceiveEvent` 监听器内的主动回包（均为独立请求，非转发自身，不会自递归）、`WorldChangeEvent` 里的 `thePlayer` 使用（仅清状态）、`dzE` 累计（每 tick 被消耗为 elapsedTicks，无需清零）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十六道门禁全通过。

## 2026-12-13 — 门禁扩展：GL 状态泄漏（B31.6）

- 新增第十六道门禁 `gl_state_leak`：渲染监听器里 `GlStateManager.disableX()` 必须有对应 `enableX()`（或整段有 `pushAttrib/popAttrib` 保护），否则关掉的光照/剔除/深度会一直保持到下一帧的原版渲染，表现为整个世界变暗、方块穿透或 UI 发黑。
- 负向测试通过：给 `BarrierESP` 加一个不还原的 `disableCull()` 后 `gl_state_leak=1`，恢复后归零。
- 顺带核对了 Mode 子类生命周期、`SimpleDateFormat` 使用线程、`dzE` 累加上限、`capabilities` 还原配对，均无问题。
- 当前十六道门禁全 0；Java 8 隔离 classpath：`ok=8243 / other=0`。

## 2026-12-13 — 优化：两处每 tick 的 Random 分配（B31.5）

- `BloxdFlight` 每 tick `new Random()` 只为取两个随机浮点，`WatchdogJumpSprint` 同样（且结果被丢弃）。改成 `ThreadLocalRandom`，消除每 tick 一次对象分配；顺带删掉不再使用的 `java.util.Random` 导入。
- 顺带核对了渲染监听器的 GL 状态复位（`disableTexture2D`/`disableLighting`/`disableDepth` 等均有对应 enable 或 `pushAttrib/popAttrib` 保护），以及 `FontManager.a()` 的重复调用（内部有 Map 缓存，只是哈希查找）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十五道门禁全通过。

## 2026-12-13 — 门禁扩展：GL 栈配平（B31.4）

- 新增第十五道门禁 `gl_unbalanced`：`Render2DEvent`/`Render3DEvent` 监听器内的 `pushMatrix/pushAttrib` 数量必须等于 `popMatrix/popAttrib`。不配平会让后续所有 UI 沿错误的变换矩阵绘制，表现为整个界面错位，而且很难定位到具体模块。
- 负向测试通过：删掉 `TargetCircle` 的一个 `popMatrix()` 后 `gl_unbalanced=1`，恢复后归零。
- 当前十五道门禁全 0；Java 8 隔离 classpath：`ok=8243 / other=0`。

## 2026-12-13 — 修复：VPN Status 在 onEnable 里递归 toggle（B31.3）

- `VPN Status - RavenB4` 的 `onEnable` 打印报错后调用 `this.toggle()`：在启用流程内部再走一次完整的 `setEnabled`，语义绕且依赖"外层还会继续走完 superEnable"这一隐含行为。
- 改为直接 `setEnabled(false)`，并把提示写清楚原因（上游依赖服务端状态接口，客户端拿不到 VPN 检测数据）。
- 顺带核对了其余在 `onEnable` 里自关闭的模块（`ClickAssist`/`Panic`/`QuickTurn`/`Tower`/`Limbo` 等）：都是条件式 `setEnabled(false)`，用于"条件不满足就不开"，属正确用法。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十四道门禁全通过。

## 2026-12-13 — 修复：配置保存遇到空值时整份失败（B31.2）

- 保存配置时 `StringValue` 直接 `s1.replace("%", ...)`：脚本/后端把字符串设成 null 就会 NPE，`save()` 抛出后**整份配置都不会落盘**，玩家会以为"设置全丢了"。
- `DragValue` 的 `apP`/`aHe` 为 null 时也会 NPE，同样会中断保存。
- 两处补空判：字符串 null 按空串保存，DragValue 缺坐标时跳过该项。
- 顺带核对了 `AttackEvent` 派发处均正确判 `isCancelled`、`ResourcePackSpoof` 取消后主动回包属设计、`isUsingItem()` 下 `getHeldItem()` 非空（MC 保证）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十四道门禁全通过。

## 2026-12-13 — 修复：配置颜色通道未夹取（B31.1）

- `ConfigFile` 读 `ColorValue` 的 `red/green/blue/alpha` 时直接 `new Color(int,...)`；Java 的 `Color(int,int,int,int)` 只取低 8 位，配置里手写 `999` 或 `-5` 会静默变成另一个颜色（例如 999 → 231），用户以为是"配置没生效"。
- 新增 `sanitizeChannel` 夹到 0..255，四处通道全部走它。
- 顺带核对了渲染监听器的 GL 矩阵栈配平（push/pop 数量一致、无早退跳过 pop）、HUD 拖拽已由 `DragComponent` 夹在屏幕内、`Chat` 的 `Vector2d` 副本确有用途。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十四道门禁全通过。

## 2026-12-13 — 汇总 B30.1–B30.9（B31.0，大版本）

本轮大版本汇总 B30.1–B30.9 的全部修复：

- `ThrowableAura` 静默切槽不发 C09，投掷物实际投不出去（B30.1）。
- 线程可见性：`StopWatch.millis`、9 个模块静态标志、组件层 12 个静态标志全部改 `volatile`（B30.2/B30.3/B30.5）。
- `Tick Base` 借用 Back Track 的描述键、`Aim Back Track` 描述键拼错（B30.6）。
- 两个 HitBoxes 模块别名只差大小写，`.bind`/配置键互相抢（B30.8）。
- `KillAura` 选取距离可能被压到 0（B30.9）。
- 门禁从十二道扩到**十四道**：新增 `static_visibility`（Netty 写静态必须 volatile，覆盖 module + component、Receive + Send）、`desc_mismatch`（描述键必须归属自身模块），并把 `dup_first_alias` 改为大小写不敏感；三道都做了负向测试。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十四道门禁全通过。

## 2026-12-13 — 修复：KillAura 选取距离可能归零（B30.9）

- `KillAura` 的 `MouseOver` 钩子写 `setRange(dA() + range - 3.0)`：`range` 当前下限是 3，所以增量恰为 0；一旦把下限调小（或配置被手改成 3 以下），选取距离会变成 0/负数，KillAura 直接选不中任何目标，且现象很难归因。
- 加 `Math.max(1.0, ...)` 下限保护。
- 顺带核对了全部别名（542 个）无大小写冲突、ModeValue 内无重名子模式、`attackEntity` 前均有空判、`onEnable` 写全局状态均有 `onDisable` 还原。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十四道门禁全通过。

## 2026-12-13 — 修复：两个 HitBoxes 模块别名撞车（B30.8）

- `HitboxesSlinky`（COMBAT，射线重算选取）与 `HitBoxesSlinky`（GHOST，MouseOver 扩张）别名只差大小写：`Hitboxes - Slinky` / `HitBoxes - Slinky`。别名查找是 `equalsIgnoreCase`，两者会互相抢 `.bind` 与配置键，命中哪个取决于注册顺序。
- ghost 版改名 `HitBoxes Expand - Slinky` 以区分。
- `dup_first_alias` 门禁改为大小写不敏感，负向测试通过（改回原名立刻报 `DUP_FIRST_ALIAS`）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十四道门禁全通过。

## 2026-12-13 — 门禁扩展：描述键归属校验（B30.7）

- 新增第十四道门禁 `desc_mismatch`：模块 `description` 键里的模块段必须与类名互含，禁止借用其它模块的描述（B30.6 的根因类别）。
- 白名单保留 4 个历史命名（`bwutils`/`antifsuffocate`/`projectionesp`/`eagle`/`aimbacktract`），它们的文案本身正确。
- 负向测试通过：把 `TickBase` 改回借用 `legitreach.description` 时 `desc_mismatch=1`，恢复后归零。
- 当前十四道门禁全 0；Java 8 隔离 classpath：`ok=8243 / other=0`。

## 2026-12-13 — 修复：两个模块描述文案错配（B30.6）

- `Tick Base` 的 `description` 指向 `module.combat.legitreach.description`（**Back Track 的描述**），而 `module.combat.tickbase.description` 根本不存在——GUI 里会显示别人的说明。
- `Aim Back Track` 的描述键拼成 `module.ghost.aimbacktract.description`（多一个 t），命中的是遗留错键。
- 两处代码引用改正，并补齐 8 个语言包的正确文案（中文：`与服务器对齐移动 tick…` / `可以攻击实体过去的位置`）。
- 顺带用脚本核对了全部 641 个模块的 name/description 键与类名语义，其余 4 处差异（`bwutils`/`antifsuffocate`/`projectionesp`/`eagle`）是历史命名，键均存在且文案正确，不改。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十三道门禁全通过。

## 2026-12-13 — 修复：组件层跨线程静态标志（B30.5）

- 组件层（`component/impl`）同样有 Netty 写、主线程读的静态标志：`BadPacketsComponent.cI..cN`、`PacketQueueComponent.cP/cR/cS`、`FlyingBlinkComponent.cR`、`FlyingPacketFixComponent.il`、`ItemDamageComponent.active`、`Breaker.spoofingGround`，全部改 `volatile`。
- `static_visibility` 门禁原本只扫 `module/impl`，现已扩展到 `component/impl`，并同时覆盖 `PacketSendEvent`（发包也在 Netty 线程）。扩展后立刻命中 `ItemDamageComponent.active`，修掉后归零。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十三道门禁全通过。

## 2026-12-13 — 门禁扩展：跨线程静态可见性（B30.4）

- 新增第十三道门禁 `static_visibility`：`PacketReceiveEvent` 监听器（Netty 线程）里写入的 `static` 非 `final` 字段必须声明 `volatile`，否则主线程可能读不到最新值（B30.3 的根因类别）。
- 负向测试通过：把 `Breaker.breakingBed` 改回非 volatile，`static_visibility=1`；恢复后归零。
- 当前十三道门禁全 0；Java 8 隔离 classpath：`ok=8243 / other=0`。

## 2026-12-13 — 修复：跨线程静态标志缺少可见性（B30.3）

- 9 个模块的静态标志在 **Netty 线程写、主线程读**，但都不是 `volatile`：`WatchdogVelocity.dj/velocityCancelled`、`WatchdogPredictionVelocity.dj`、`Sprint.predictionTicks`、`WatchdogFlight.active`、`WatchdogFireBall(LongJump|2LongJump).active/boosting`、`Breaker.breakingBed`、`GrimServer19NoFall.holdingPackets`、`WatchdogJumpSprint.blockChanged`。
- 无内存屏障时主线程可能长时间读不到最新值，表现为"扣包/放包判断慢一拍"、"战斗状态切换延迟"；这些标志同时被 `LegitReach`/`LagBreak` 等外部模块读取，影响面更大。
- 全部改为 `volatile`，无行为变化。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十二道门禁全通过。

## 2026-12-13 — 修复：StopWatch 跨线程可见性（B30.2）

- `StopWatch.millis` 是裸 `public long`。全项目 130+ 处使用，其中大量是"Netty 线程 `aX()` 重置、主线程 `T()` 判断超时"（卡包/延迟类模块），缺少内存屏障时主线程可能长时间读到旧值，表现为延迟包该放不放、该收不收；32 位 JVM 上 `long` 还有撕裂风险。
- 改为 `volatile long`，写路径只多一次屏障，开销可忽略。
- 顺带复扫了 PacketReceive 监听器里的 `capabilities`/`currentItem`/`setSprinting`/`setPosition` 写入与 C09 发包，全部已有 `MainThreadUtil` 回主线程或本身在主线程，无新问题。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十二道门禁全通过。

## 2026-12-13 — 修复：ThrowableAura 静默切槽不发包（B30.1）

- `ThrowableAura` 的自动换槽只改本地 `inventory.currentItem`，**从不发 C09（`client.l`）**：服务端始终认为玩家还在原槽，投掷物按原槽处理，等于投不出去；关闭模块后本地槽位也可能和服务端不一致。
- 切到投掷物槽、两处切回、`onDisable` 切回，四处全部补 `PacketUtil.sendNoEvent(new l(slot))`。
- 顺带核对了其它切槽模块：`SilentMurder`/`AutoWeaponSlinky`/`AutoWeaponMoonLight`/`AutoSwapRavenB4` 均已 `syncCurrentPlayItem` 或发 C09；`AutoAnduril` 关闭时有切回原槽。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十二道门禁全通过。

## 2026-12-13 — 汇总 B29.1–B29.9（B30.0，大版本）

本轮大版本汇总 B29.1–B29.9 的全部修复，主线索是"能关掉、能保存、能显示"：

- **线程**：`Pathfinder` 每次寻路泄漏一个非守护线程池；账号/配置 UI 线程全改守护；ViaMCP 初始化线程改守护（B29.1/B29.2）。
- **配置**：`Mode` 缺 `toString()`，配置里写的是对象地址，**重启后所有子模式选择丢失**（B29.6）；`DragValue` 在 `ScaledResolution` 为空时 NPE，HUD 坐标静默加载失败（B29.7）。
- **生命周期**：16 个模块的 `onEnable` 直接解引用 `thePlayer`，主菜单/切服启用会失败回滚（B29.8）。
- **HUD**：名牌三个模式与聊天在 F1 下仍显示（B29.5）；会话统计 7 个 i18n 键在 8 个语言包全缺（B29.4）；删除 `Watchdog Fast` 死比较（B29.3）。
- **门禁**：新增 `mode_no_tostring`、`enable_player_deref`，共**十二道**，均做负向测试（B29.9）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十二道门禁全通过。

## 2026-12-13 — 门禁扩展：模式序列化与 onEnable 空判（B29.9）

- 把本轮手工发现的缺陷固化成 `check_jar` 的两道新门禁（共十二道）：
  - `mode_no_tostring`：`Mode` 必须覆写 `toString()`——配置保存依赖它，缺了会把对象地址写进配置、重启后所有模式选择丢失（B29.6 的根因）。
  - `enable_player_deref`：`onEnable` 里出现 `aEg.thePlayer.` 必须有 `thePlayer == null` 前置判断——主菜单启用否则 NPE 回滚（B29.8 的根因）。
- 两道门禁都做了负向测试：删掉 `Mode.toString` 时 `mode_no_tostring=1`，恢复后归零。
- 当前全部十二道门禁为 0。
- Java 8 隔离 classpath：`ok=8243 / other=0`。

## 2026-12-13 — 修复：16 个模块在主菜单启用即失败（B29.8）

- `onEnable` 里直接读 `aEg.thePlayer` 的 16 个模块：`MiniBloxDisabler`/`MiniBloxSpeed`/`VerusSpeed`/`WatchdogSpeed`/`VulcanPhase`/`WatchdogJumpSprint`/`WatchdogTower`/`FuncraftFlight`/`MatrixDamageFlight`/`MiniBloxFlight`/`SkyCaveFlight`/`ZoneCraftFlight`/`WatchdogFlight`/`BloxdLongJump`/`VulcanLongJump`/`WatchdogWater118LongJump`。
- 在主菜单或切服瞬间（`thePlayer == null`）启用会 NPE，`Module.setEnabled` 捕获后回滚，表现为"点了没反应"；配置文件里 `state=true` 的模块进服后也不会自动开。
- 全部补 `thePlayer == null` 前置返回。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：HUD 坐标加载时 ScaledResolution 为空（B29.7）

- `DragValue.n()`（配置加载、脚本设置 HUD 坐标都走这里）直接读 `aEg.jY` 的宽高；启动早期 `jY` 还没生成时会 NPE，整个配置加载被外层 `catch` 吞掉，玩家看到的只是"HUD 位置没保存住"。
- 补 `ScaledResolution == null` 判断：只记录坐标，跳过居中换算。
- 顺带核对了模块级设置键的唯一性（`名称 in 别名 Module` / `名称 in 模式名 Mode`），未发现真实的键碰撞。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：模式选择无法保存（B29.6）

- **严重**：配置保存用 `((ListValue) value).wo().toString()` 落盘，而 `Mode`/`SubMode` 都没覆写 `toString()`——保存下来的是 `com.alan.clients.value.impl.SubMode@1a2b3c` 这种对象地址。重启后读配置按名字匹配永远失败，**所有模块的子模式选择都会丢回默认**。
- 给 `Mode` 补 `toString()` 返回模式名；配置保存处显式取 `Mode#getName()`（不再依赖实现类覆写）。
- 顺带确认全部取模/除法除数的最小值 ≥ 0.1（`APS`/`Smooth`/`Zoom Factor`/`Bunny Friction`/`Pulse Ticks` 等），不存在除零。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：F1 仍显示名牌与聊天（B29.5）

- 名牌三个模式（`Vanilla`/`Modern`/`Classic NameTags`）在各自的 `Render2D` 里绘制，父模块 `NameTags` 没有自己的 2D 绘制，所以上一轮的父级判定拦不住它们——F1 时名牌仍然显示。三个模式各自补 `hideGUI` 判断。
- `Chat` 的 `renderChat` 在 F1 时仍然绘制聊天框；原版 F1 会隐藏聊天。补判断，但正在输入（聊天界面打开）时照常渲染输入框。
- `LegitReach`/`Spotify`/`Debugger` 按设计不受 F1 影响（门禁白名单），`KillAura` 已在 B27.3 处理。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：会话统计 HUD 缺 i18n 键（B29.4）

- `ModernSessionStats` 通过 `Localization.ce(...)` 取 `session`/`Information`/`h `/`m `/`s `/`You have gotten `/`You have won ` 这 7 个键，但所有语言包都没有——中文界面会直接显示英文原文，混排很明显。
- 7 个键补齐到全部 8 个语言包（zh/fr/es/tk/sv/pl/ru + en），中文为「会话统计/信息/小时/分/秒/你已获得/你已获胜」。
- 顺带用脚本校验了全部 `@ModuleInfo` 描述键与 `Localization.ce` 键，除这 7 个外无缺失。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：Scaffold 疾跑模式名死比较（B29.3）

- `WatchdogJumpComponent` 判 `sprint.wo().getName().equals("Watchdog Fast")`，但 `Scaffold.sprint` 从未注册该模式（只有 `Watchdog Jump`/`Watchdog Prediction`/`Watchdog` 等）。死比较没有效果，反而容易让人以为存在该模式。
- 用脚本对全部 `.wo().getName().equals("...")` 与已注册的 SubMode/Mode 名做全量比对，只有这一处不匹配，其余全部有效。
- 删除该死比较。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：ViaMCP 初始化线程非守护（B29.2）

- `Client.init` 里 ViaMCP 初始化用的是裸 `new Thread(...)`，非守护：初始化卡住（网络/反射异常）时关闭游戏 JVM 不退出。
- 改为守护线程 `Axtroxx-ViaMCP`，并加 `try/catch Throwable`，初始化失败只记日志，不影响客户端启动。
- 其余线程池（`ExecutorAccess`/`Nuker`/`ChatImage`/`Translator`/`ServerFinder`/`MicrosoftLogin`/`ConfigFile`/`Spotify`）均已用守护线程工厂，无需改动。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：线程泄漏与关不掉的进程（B29.1）

- `Pathfinder.run()` 每次寻路都 `Executors.newFixedThreadPool(1)` 且**从不 shutdown**：每寻路一次泄漏一个**非守护**线程池，关游戏后 JVM 退不出去。改为共享守护线程池；构造期 `thePlayer` 为空时不再 NPE。
- 账号/配置相关 UI 线程全部是裸 `new Thread(...)`（非守护）：`ScriptScreen` 在线配置拉取、`AddCrackedScreen` 随机名、`AddSessionIDScreen` 登录、`AddCookieScreen` 文件选择/登录、`AddLocaltsScreen` 订单/状态/库存/购买/商品加载。网络或文件对话框卡住时游戏关不掉，统一改走守护线程。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 汇总 B28.1–B28.9 + onEnable 空判（B29.0，大版本）

本轮大版本汇总 B28.1–B28.9 的全部修复（主线索：模块关闭/切换后残留的全局状态与按键）：

- `WatchdogJumpComponent` 的 `crd` 只在疾跑模式命中时写、从不复位，切走后永久禁用自动下蹲/掉落（B28.1）。
- `GrimServer19NoFall` 用静态标志扣包，关闭后包被永久扣住且标志污染下次启用（B28.2）。
- `GrimReduceVelocity` 完全没有 `onDisable`，静态 `dj` 让 `LegitReach` 的 BackTrack 永久失效（B28.3）。
- `WatchdogPredictionVelocity` 关闭时只补发包、不清静态 `dj`/`releasing`（B28.4）。
- `KillAura` 关闭时强置右键松开且不复位 `blocking`/`attacking` 等静态标志（B28.5）。
- `Sprint` 关闭时疾跑/右键键不复位（B28.6）。
- `GrimSpeed`/`WatchdogFlight`/`WatchdogTower`/`BowAimbot`（Old/New）按键不复位（B28.7）。
- `Speedometer` 垂直速度被乘了两次 20（B28.8）；`BPSCounter` 首次采样/换世界刷出天文数字（B28.9）。
- 本轮（B29.0）：`WatchdogPredictionFlight.onEnable` 补 `thePlayer` 空判，主菜单/切服时启用不再失败回滚。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：BPS 首次采样与换世界（B28.9）

- `BPSCounter` 的 `lastPosition` 初始化为 `(0,0,0)`：进服后第一 tick 会算出"从世界原点到玩家"的距离 ×20，BPS 显示成天文数字；换世界/传送后也会瞬间刷一次错误峰值。
- 加 `primed` 标记：第一次采样只记录基线不出数；`WorldChangeEvent` 与 `onEnable` 重置基线，换世界/重新启用后重新采样。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：Speedometer 垂直速度放大 20 倍（B28.8）

- `Speedometer - Augustus` 的 `Vertical Only` 分支先把 `motionY` 乘 20（`motionY` 本身就是每 tick 速度），随后统一换算又乘一次 20，显示的垂直速度被放大 **400 倍**的位移、实际是 20 倍数值；同时因为超过 10 的传送阈值，正常下落也会被判成传送并归零。
- 去掉分支里多余的 `* 20.0`，统一由后面的 `step * 20.0` 换算。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：更多模块关闭时按键不复位（B28.7）

- `GrimSpeed`：`onDisable` 强置 `keyBindSneak/keyBindJump=false`，玩家仍按着键时会丢失输入；改为按物理输入还原。
- `WatchdogFlight`：更新里会强制松开跳跃键，`onDisable` 补还原。
- `WatchdogTower`：塔式放置强制按下跳跃键，切模式/关闭时补还原。
- `BowAimbot - Augustus`（Old/New 两个模式）：`autoShoot` 强制松开右键，`onDisable` 补还原（之前只有 `target = null`）。
- `FreeCam`/`SprintResetSlinky`/`EagleBase`/`Breaker` 已按记录的原值还原，无需改动。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：Sprint 关闭后疾跑/右键残留（B28.6）

- `Sprint` 的 Watchdog Prediction 分支会强制 `cgG`（疾跑）与 `cgI`（右键）按下/松开，但 `onDisable` 里只强置了 `cgI=false`，且没有还原 `cgG`。
- 关闭后若玩家仍按着右键，会一直"松开"到下一次按键事件；疾跑键也会残留模拟值。
- `onDisable` 改为按 `GameSettings.isKeyDown` 还原 `cgG` 与 `cgI`。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：KillAura 关闭时状态与右键残留（B28.5）

- `KillAura.onDisable` 把右键 `cgI` 强置 `setPressed(false)`：玩家仍按着右键时，会一直"松开"到下一次按键事件，表现为用不了物品/吃不了药。
- 静态 `blocking`/`attacking`/`inReach`/`blockPacketSent`/`canAttack` 关闭时未复位；这些标志被 `Sprint`/`WatchdogPredictionSpeed`/`LegitSpeed`/`SlimeNCPFlight`/`WatchdogPredictionNoSlow` 直接读取（不判 KillAura 是否启用），残留会导致这些模块误判"正在格挡/攻击"。
- 改为按物理输入还原右键，并在关闭时统一复位上述静态标志。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：WatchdogPredictionVelocity 静态标志残留（B28.4）

- `WatchdogPredictionVelocity.onDisable` 只补发了扣住的包，没有复位静态 `dj`/`releasing`。这两个标志被 `LegitReach`（BackTrack）和 `LagBreak` 读取；关闭模块后它们会永久保持 true，导致 BackTrack/LagBreak 从此不再触发。
- `onDisable` 补 `dj = false; releasing = false;`。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：GrimReduceVelocity 没有 onDisable（B28.3）

- `GrimReduceVelocity` 用**静态** `dj`/`dk` 表示"正在扣击退包"，被 `LegitReach` 等多处读取；但它**完全没有 `onDisable`**。中途关闭/切模式后 `dj` 会永久为 true，`LegitReach` 的 BackTrack 从此永远不再触发；扣住的 S12/事务/实体包也不会补发。
- 补 `onDisable`：先 `flushDelayed()` 补发全部 delayedPackets 并复位 `flushingPackets`，再清 `dj`/`dk`。
- 顺带核对其它速度模块的静态标志（`GrimVelocity`/`WatchdogVelocity`/`WatchdogPredictionVelocity`）：均有对应复位，无需改动。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：Grim NoFall 关闭后包被永久扣住（B28.2）

- `GrimServer19NoFall` 用**静态** `holdingPackets` 扣住 S12/事务/心跳包，只在 `onPreUpdate` 里等"落地"才补发。中途关闭模块或切到别的 NoFall 模式时没人补发，包会被永久扣住；而且这个静态标志会污染下一次启用。
- `onDisable` 里补：`releasing=true` → 补发全部 heldPackets → 清空 → `holdingPackets=false`，并复位 `shouldNoFall`/`shouldJump`。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：WatchdogJump 组件残留 crd（B28.1）

- `WatchdogJumpComponent`（Scaffold 的 Watchdog Jump/Fast 疾跑辅助）在 PreMotion 里写 `thePlayer.crd = true`，但**没有任何复位路径**：把 Scaffold 的疾跑模式切走、或直接关掉 Scaffold 后，`crd` 会永久保持 true，导致自动下蹲/掉落被永久禁用。
- 补 `appliedCrd` 标记与 `resetCrd()`：只有本组件确实写过才复位；Scaffold 为空、或疾跑模式不再是 Watchdog Jump/Fast 时立即复位。
- 顺带核对了其它 `crd=true` 写入点（`WatchdogCriticals`/`WatchdogVelocity`/`WatchdogFlight`/`Timer`/`Fences`）：均有对应的 `onDisable` 复位。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 汇总 B27.1–B27.9 + 渲染空判（B28.0，大版本）

本轮大版本汇总 B27.1–B27.9 的全部修复：

- 射线视线向量 Z 轴镜像修正（`Hitbox`/`Reach`/`Hitboxes`/`ReachCombat` + 两个 Velocity 的 FOV 判定）（B27.1）。
- `DamageTint` 每帧分配改为按 alpha 变化缓存（B27.2）。
- **F1 隐藏失效**：数组列表/会话统计误判 F3 的 `bJf`，改为 `hideGUI`；补 12 处漏判的 2D 绘制（B27.3）。
- `AutoClicker` 残留 `leftClickCounter=-1` 与抖动偏移复位（B27.4）。
- 14 个模块关闭时补 `BlinkComponent.dispatch()`，不再让位置包卡到 99.9s 超时（B27.5）。
- `NumberValue`/`BoundsNumberValue` 的 `setValueAsObject` 补 clamp，配置/脚本越界值不再进运行时（B27.6）。
- **鼠标触发失效**：`Hitbox`/`ClickAssist` 按 LWJGL 的 100+ 编码判键，与事件实际传的原始键号不符（B27.7）。
- `AttackEvent` 目标可被上游置空，`TeleportAura`/`LegitWTap` 补空判（B27.8）。
- `BooleanValue` 切换子模式时 `onEnable`/`onDisable` 各执行两遍，改为只走 `unregister()`/`a()`（B27.9）。
- 本轮（B28.0）：`Ambience`/`OreESP`/`Flight` 的 3D 渲染补世界/玩家空判，避免进服瞬间 NPE。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：BooleanValue 开关子模式时生命周期执行两遍（B27.9）

- `BooleanValue.setValueAsObject`（配置加载、后端同步都走这条路径）先手动 `mode.onDisable()` 再 `mode.unregister()`，而 `unregister()` 内部本来就调 `onDisable()`；启用分支又 `mode.a()`（内部调 `onEnable()`）后再补一次 `onEnable()`。
- 结果：每次切换带子模式的布尔开关，子模式的 `onDisable`/`onEnable` 各执行两次——重复扣包、重复复位全局状态（如 timer、crd）、重复注册/解绑监听器。
- 改为只调用 `unregister()` / `a()`，生命周期回到 `Mode` 自身的配对逻辑。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：AttackEvent 目标可被上游置空（B27.8）

- `AttackEvent` 是可取消事件，监听器可以 `setLiving(null)` 或换成别的实体。`TeleportAura` 取消检查后直接解引用 `getLiving()` 去寻路，`LegitWTap` 直接读 `hurtTime`——任一上游模块把目标清空就 NPE。
- `TeleportAura` 补 null/死亡判定后再寻路；`LegitWTap` 补 null 判定。
- 其余 70 多个 `AttackEvent` 监听器已逐个核对，均先做了 `getLiving()` 空判或 `instanceof`，无需改动。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：两个模块的鼠标触发键位判错（B27.7）

- `MouseButtonEvent` 派发的是**原始键号**（0=左键 1=右键 2=中键），`MCF` 与 `KeybindManager` 按这个约定工作正常。
- 但 `Hitbox - RavenB4` 判 `cW() != 100`（按 LWJGL 的 100+ 编码），`ClickAssist - RavenB4` 做 `cW() - 100` 再判 0/1——两者拿到的永远是 0..5，条件恒假，**鼠标触发路径从未生效**。
- 分别改为 `cW() != 0` 与直接用 `cW()`，与事件约定一致。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：配置/脚本写入的数值绕过范围夹取（B27.6）

- `NumberValue` / `BoundsNumberValue` 的 `setValueAsObject` 直接走 `Value` 基类实现，**绕过了 `n()` 里的 `clamp`**。配置加载、脚本 API、后端同步全部走这条路径，手改配置文件或旧版配置写进越界数值（如速度 999、旋转 1e9）会直接进运行时。
- 两个类都补 `setValueAsObject` override：数值先 `clamp` 再写入，非数值保持原行为。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：关闭模块后 blink 扣包不释放（B27.5）

- 一批模块用 `BlinkComponent.a(...)` 扣住位置/交互包，超时窗口最长 **99.9 秒**（`WatchdogBlinkNoFall`）；但关闭模块时没有 `dispatch()`，位置包会一直卡到超时，表现为"关了模块人还在原地卡住/交互失灵"。
- 补齐 14 个模块的 `onDisable`：`PingSpoof`/`CubecraftBedrockDisabler`/`VerusChecksDisabler`/`MMCReachDisabler`/`BlinkAntiVoid` 新增；`MiniBloxDisabler`/`MiniBloxSpeed`/`Vulcan2Flight`/`MMCFireballFlight`/`WatchdogBlinkNoFall`/`WatchdogVelocity`/`VulcanVelocity`/`WatchdogDolphin118Jesus`/`Watchdog2LongJump` 在已有 `onDisable` 开头补 `dispatch()`。`MMCReachDisabler` 同时清掉 `PacketQueueComponent.cR`。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：AutoClicker 残留左键计数与抖动偏移（B27.4）

- `AutoClicker` 在 `Render3DEvent` 里每帧把 `leftClickCounter` 写成 `-1`，这是持久字段；关闭模块后原版"按住左键的破坏延迟"仍被跳过，第一下挖掘行为异常。补 `onEnable`/`onDisable` 归零。
- 同一模块的 `jitter` 会写 `EntityRenderer.bIp/bIq`（屏幕抖动偏移），关闭时没清，画面会残留偏移；`onDisable` 一并归零。
- 复核了其它写 `leftClickCounter` 的模块（`NoClickDelay`/`NoHitDelayBase`/`DelayRemoverRavenB4`/`KnockbackDisplaceSlinky`/`AutoClickerSlinky`）：它们写的是 `0`（等价于原版每 tick 的自然重置），关闭后不会留下异常状态，无需改动。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：F1 隐藏对 HUD 不生效（B27.3）

- **根因**：`GameSettings.bJf` 是 **F3 调试屏**开关，不是 F1 的 `hideGUI`。数组列表（Classic/Modern/Wurst Interface）、会话统计（Modern/Rue SessionStats）只判了 `bJf`，按 F1 时 HUD 照样显示。
- 这 5 处统一改为判 `gameSettings.hideGUI`；顺带补上 `NametagsBase`/`IndicatorsBase`/8 个 TargetInfo 模式/`KillAura` 的 FOV 圈/`MiniBloxTeleport` 提示/`WatchdogBlinkNoFall` 计数这些漏判 `hideGUI` 的 2D 绘制。
- `check_jar` 的 `hud_no_hidegui` 门禁改为只覆盖 `Module` 本身（`Mode<T>` 子类由父模块生命周期管理），避免对父模块已判定的模式重复报错。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：受击红屏每帧分配（B27.2）

- `DamageTint - Raven`：受击期间每帧都 `new Color(255,0,0,alpha)`，alpha 在 `hurtTime` 递减期间每帧都会变。改为只在 alpha 变化时重建，关闭时重置缓存，和 `LowHpTint` 的处理保持一致。
- 顺带复核了 6 个 HUD（`PlayTime`/`Memory`/`Clock`/`HungerDisplay`/`Speedometer`/`BreakIndicator`/`CompassHUD`）的格式化缓存、`Hitbox` 等模块的选目标路径，未发现新的每帧分配或越界。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：其余射线模块的视线向量（B27.1）

- B26.8 只修了 `Piercing`，同类推导还有 5 个模块：`Hitbox - RavenB4`、`Reach - RavenB4`、`Hitboxes - Slinky`、`Hitboxes Weapon - Slinky`、`Reach Combat - Slinky`。它们都用 `-yaw-180` 推视线，X/Y 正确但 **Z 分量符号反**，射线实际落在沿 Z 轴的镜像方向——表现为"准星对着人却选不中/选到反方向"。
- 统一改为 MC `Entity#getVectorForRotation` 公式（`look=(-sin(yaw)cos(pitch), -sin(pitch), cos(yaw)cos(pitch))`）。
- `Velocity Combat - Slinky` / `Velocity Reduce - Slinky` 的 FOV 判定同样写错：改为参考实现的 `facing = -yaw*PI/180 - PI`，`dot = sin(facing)*motionX + cos(facing)*motionZ`，否则"只减正面击退"会按镜像方向判角。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 汇总 B26.1–B26.9 + 按键状态复位（B27.0，大版本）

本轮大版本汇总 B26.1–B26.9 的全部修复，并新增「模拟按键不复位」整类问题：

- HUD `hideGUI` 补齐（B26.1/B26.2，9 个 HUD），`hud_no_hidegui` 升为第十道门禁（B26.3）。
- `TPAura - Augustus` / `AutoBlockFake - RavenB4` 补好友/队友/机器人过滤（B26.4/B26.5）。
- `Crosshair` 新增 Rainbow（B26.6）；`Hitbox - RavenB4` 乘数上限 5.0→2.0（B26.7）。
- `Piercing - Slinky` 视线向量 Z 轴符号修正；`MLGHelper - Augustus` 改判水桶并补 `-1` 落差偏移；`StaffDetector - Hypixel` 补 S3E 空值/世界判空（B26.8）。
- `LegitReach` 改用 volatile 坐标 + 实体 ID，消除 Netty/主线程共用可变 `Vec3` 的竞态（B26.9）。
- **模拟按键复位**（B27.0）：`LegitWTap`/`LegitScaffold`/`Twerk`/`Tweaks`/`LegitSprint`/`DisabledSprint`/`WatchdogJumpSprintHelper`/`BowAimbot`/`WatchdogPredictionNoSlow`/`WatchdogBypass`/`WatchdogTerrainSpeed`/`GrimServer19NoFall`/`VerusDownwards`/`MMCTower` 关闭或切模式时按 `GameSettings.isKeyDown`（物理输入）还原按键，不再把疾跑/跳跃/潜行/右键锁死。
- `PacketlessDamageComponent` 补 `WorldChangeEvent` 复位与空判，避免全局 timer 停在自定义倍率。
- `WatchdogJumpSprintHelper` 的 0.5 倍率改为「写过才复位」，不再覆盖其它模块的 timer。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：LegitReach 跨线程竞态（B26.9）

- `LegitReach`（别名 Back Track）：`realTargetPosition` 是一个可变 `Vec3`，Netty 线程在收 S14/S18 时原地改写 x/y/z，主线程同时读它算距离与渲染框——典型的 torn read；同时 Netty 侧读 `targetEntity.getEntityId()`，而主线程可能已把它置 null，直接 NPE。
- 改为 `volatile` 的三个 `double` 坐标 + `volatile int targetEntityId`：Netty 只按实体 ID 比对，不再碰实体引用；主线程用同一组坐标算距离/画框。距离计算内联 `Vec3#N` 的语义（到玩家脚底坐标的欧氏距离），行为不变。
- 补 `onDisable` 清理 target/坐标状态，切世界或关模块不会残留上一个目标的 ID。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-13 — 修复：Piercing 视线方向 / MLGHelper 判定（B26.8）

- `Piercing - Slinky`：视线向量 Z 轴符号反了（用 `-yaw-180` 推导导致射线落在身后镜像方向），改为直接套 MC `Entity#getLook` 公式（`lookY=-sin(pitch)`）。这是选实体错误的主因。
- `MLGHelper - Augustus`：手持判断误用空桶 `Items.bucket`（放不出水，提示永远不触发），改为 `Items.water_bucket`；落差分类补上参考实现的 `-1` 偏移（站在方块顶面时从脚下起算），否则高度表整体差一格。
- `StaffDetector - Hypixel`：`S3EPacketTeams` 的队名前缀/成员列表在 REMOVE 等动作里可能为 null，Netty 线程上 NPE 会静默中断；补 null/空集合判空，`Render3D` 补世界判空。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-12 — 参数收紧：Hitbox 乘数上限（B26.7）

- `Hitbox - RavenB4` 的 `Multiplier` 上限从 5.0 收紧到 2.0（5 倍命中箱视觉离谱且易误点；纯客户端射线检测、不发包，不影响服务端校验）。
- 顺带核实 `Reach - RavenB4` 的 min/max 已用 `Math.min/max` 保护，用户把 min 调高于 max 也不会抛 `IllegalArgumentException`。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-12 — 功能补齐：Crosshair 增加 Rainbow（B26.6）

- 现有 `Crosshair` 已有 Cross/T/Dot、长度/粗细/间隔/缩放/颜色/阴影/命中反馈，补齐 Augustus CrossHair 的 `Rainbow` 设置（色相随时间循环，开启时覆盖自定义颜色）。
- 顺带核对：`Scoreboard`（现有 ScoreBoard 更完整）、`ItemEsp`（Aug 版为空壳）、`Barriers`/`CustomGlint`（Glint 模块已覆盖）均无需另加。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-12 — 深度检查修复：AutoBlockFake 对队友触发（B26.5）

- `AutoBlockFakeRavenB4.hasTarget()` 只按距离判附近有无实体，队友/好友/机器人在范围内也会触发假格挡；补同样的过滤（FriendManager/sameTeam/TeamsAugustus/BotManager）。
- 其余候选核对：`BeverageNotify`/`EnderPearlNotify` 是全服提示（应看所有人），`AutoBlock*Slinky`/`KnockbackDelay*` 是自身状态，无需过滤。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-12 — 深度检查修复：TPAura 会瞬移打队友（B26.4）

- `TPAuraAugustus` 自写目标循环，`validType` 只判实体类型，**没有好友/队友/机器人过滤** → 会瞬移攻击自己人。
- 补齐：玩家目标需通过 FriendManager、PlayerUtil.sameTeam、TeamsAugustus、BotManager、AntiBotAugustus 过滤（与 TargetComponent 及同族 KillAura 变体一致）。
- 顺带核查：`KillAuraAugustus` 走 `TargetComponent`（已含完整过滤）；`Animations` 的 16 种 Block Animation 为真实实现、无持久状态。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，十道门禁全通过。

## 2026-12-12 — 工具：check_jar 增加 hideGUI 门禁（B26.3）

- 新增 `hud_no_hidegui`：已注册模块的 Render2D 若绘制文字/矩形却未检查 `hideGUI` 即报错；白名单 Debugger/Spotify/LegitReach（设计豁免）。
- 顺带发现 `LogoffSpotFDPClient` 上一轮替换匹配到了错误位置（实际监听器未改），已用精确编辑补上 —— 再次验证「改完必须 git diff 确认」。
- 至此 check_jar 共 10 道门禁；当前全部 0 命中。
- Java 8 隔离 classpath：`ok=8243 / other=0`。

## 2026-12-12 — 深度检查修复：最后 3 个 HUD 补 hideGUI（B26.2）

- `BedTracker`、`LogoffSpotFDPClient`、`StrongholdFinderFDPClient` 的 Render2D 未检查 hideGUI，按 F1 后仍显示；补齐。
- 至此除调试/战斗提示类（Debugger、Spotify、LegitReach，按设计不受 F1 影响）外，所有已注册 HUD 均响应 F1。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，九道门禁全通过。

## 2026-12-12 — 深度检查修复：再补 6 个 HUD 的 hideGUI（B26.1）

- 继续清已注册 HUD：`AutoBlockInMyau`、`BreakIndicatorAugustus`、`DamageTagsRavenB4`、`DamageTintRaven`、`M2DESP`、`WatchdogTPAura` 的 Render2D 未检查 hideGUI，按 F1 后仍显示；统一补齐。
- 至此已注册的 HUD/目标信息模块全部响应 F1（Debugger/Spotify 等调试工具保留）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，九道门禁全通过。

## 2026-12-12 — B26.0 大版本轮（汇总 B25.1~B25.9）

满 10 进位的大版本轮，汇总并推送自 B25.0 起全部改动：

- **B25.1** `ModeValue.update` 三处空判（切换子模式生命周期已核实配对）。
- **B25.2** Disabler Expo/Raven 描述补默认模式；92 个 Base 变体核查无空壳。
- **B25.3** `WatchdogFlight.onEnable` 顺序修正（crd 校验后才写）。
- **B25.4** 移植状态文档更新（标记已移植模块）。
- **B25.5** `WatchdogFireBallLongJump`/`WatchdogPredictionVelocity` 关闭丢包修复。
- **B25.6** `CubecraftDisabler` 关闭残留交易包修复。
- **B25.7** OVERVIEW 补「打包与跨平台」要点。
- **B25.8** `check_jar` 新增 `bad_category` 门禁（共 9 道）。
- **B25.9** ScoreBoard/HotBar/HealthExhibition/BreakProgress 补 hideGUI。
- 构建通过，产物 `AxtroxxNova-B26.0.jar`（102,036,347 B）；Java 8 隔离 classpath `ok=8243 / other=0`；`check_jar` 641/0，九道门禁全通过。

## 2026-12-12 — 深度检查修复：4 个 HUD 缺 hideGUI（B25.9）

- `ScoreBoard`、`HotBar`、`HealthExhibition`、`BreakProgressRaven` 的 Render2D 未检查 `gameSettings.hideGUI`，按 F1 后仍显示。
- 四处统一补 `gameSettings == null || hideGUI` 早退。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，九道门禁全通过。

## 2026-12-12 — 工具：check_jar 增加 category 合法性门禁（B25.8）

- 新增 `bad_category`：`@ModuleInfo(category=...)` 必须是 `Category` 枚举真实值（非法值会让 GUI 分类崩溃）。
- 已反向验证：伪造 `Category.NONEXISTENT` → 正确报 `BAD_CATEGORY`。当前 641 模块全部合法。
- 至此 check_jar 共 9 道门禁。仅脚本变更；Java 8 隔离 classpath `ok=8243 / other=0`。

## 2026-12-12 — 文档：OVERVIEW 补打包与跨平台要点（B25.7）

- `docs/OVERVIEW.md` 新增「打包与跨平台（务必遵守）」：必须自带/禁止打包的依赖清单、Java 8 隔离 classpath 验证方法、禁止 System.exit/Batik/裸 Toolkit、全局状态与扣留包的 onDisable 还原要求、改完必须 `git diff` 自审。无代码/产物变更（102,036,059 B）。

## 2026-12-12 — 深度检查修复：CubecraftDisabler 关闭残留交易包（B25.6）

- `CubecraftDisabler` 会扣留 C0F 交易包，但只在 `holdTime` 到期时补发，没有 onDisable → 关闭模块时残留包永不释放，容器状态不同步。
- 补 onDisable：循环补发所有扣留包并重置计时。
- 顺带复核其余 22 个「Packet 集合」候选：`WatchdogTPAura`/`WatchdogReduceVelocity`/`GrimTestVelocity`/`GrimServer19NoFall`/`GrimReduceVelocity` 已有补发路径，其余为普通列表非包队列。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，八道门禁全通过。

## 2026-12-12 — 深度检查修复：两处扣包模块关闭丢包（B25.5）

- `WatchdogFireBallLongJump.onDisable` 直接 `heldPackets.clear()` → 扣留的 S12/S32 等包被**丢弃**，服务端永久少收（位置/交易不同步）；改为先 `PacketUtil.receive` 补发再清空。
- `WatchdogPredictionVelocity` **完全没有 onDisable** → 扣的包永久不释放；补上 onDisable 循环补发。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，八道门禁全通过。

## 2026-12-12 — 文档：移植状态清单更新（B25.4）

- `docs/PORTING_STATUS.md` 中「未移植」表已过时：`NoCameraClip`、`AntiObbyTrap`、`ThrowRod`、`Jump45` 实际都已移植，已标注。
- 「近期新增」补入 InvCleaner / ThrowRod / Jump45 / NoCameraClip / AntiObbyTrap。
- 维护约定更新为当前 8 道 check_jar 门禁清单。无代码/产物变更（102,035,729 B）。

## 2026-12-12 — 深度检查修复：WatchdogFlight onEnable 顺序（B25.3）

- `onEnable` 把 `thePlayer.crd = true` 放在最前面，之后才查 Scaffold/火球；若中途抛异常（Scaffold 为 null）`crd` 已置位且不回滚 → 永久禁止自动下蹲/掉落。
- 改为所有校验（Scaffold 判空、火球槽检查）通过后才写 `crd`。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，八道门禁全通过。

## 2026-12-12 — 修复：Disabler 变体描述不完整（B25.2）

- `Disabler - Expo` / `Disabler - Raven` 的描述未标注默认模式（两者与 Zen 同为 `Grim BadPackets`），用户无法分辨；补全为「Expo/Raven 风格 Disabler（Grim BadPackets）」。
- 核查 92 个继承 Base 的变体模块：均有不同默认值或风格标注，非空壳复制。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，八道门禁全通过。

## 2026-12-12 — 健壮性：ModeValue.update 空判（B25.1）

- 核实子模式切换生命周期：`ModeValue.update()` 会 `旧模式.unregister()`（触发 onDisable）→ 切 → `新模式.a()`（触发 onEnable），配对正确。
- 但原实现未判空：传入 null 模式、`wo()` 旧模式为 null、切换后新模式为 null 都会 NPE；补三处判空。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，八道门禁全通过。

## 2026-12-12 — B25.0 大版本轮（汇总 B24.1~B24.9）

满 10 进位的大版本轮，汇总并推送自 B24.0 起全部改动：

- **B24.1** `Animations`/`FlyingPacketFixComponent` 的 TerrainSpeed 查找未判空。
- **B24.2** `InstanceAccess.e()` 统一兜底（覆盖 277 处链式模块查找）。
- **B24.3** `InstanceAccess.d()` 组件查找兜底。
- **B24.4** `AntiAFK` 模拟按键未释放。
- **B24.5** `WatchdogSprint` 疾跑键未释放 + timer 空判。
- **B24.6** HUD 最后两处每帧 `String.format` 改缓存。
- **B24.7** `BlockPlacementFixComponent` 内部包改 `sendNoEvent`（避免事件重入）。
- **B24.8** `PingRaven`/`WaterMarkMyau` 每帧 ping 查询改定时刷新。
- **B24.9** `check_jar` 新增 `dead_settings` 门禁（已排除 42 条容器型误报）。
- 构建通过，产物 `AxtroxxNova-B25.0.jar`（102,035,598 B）；Java 8 隔离 classpath `ok=8243 / other=0`；`check_jar` 641/0，八道门禁全通过。

## 2026-12-12 — 工具：check_jar 增加死设置门禁（B24.9）

- 新增 `dead_settings`：设置项声明后从未被 `.wo()/.wA()/wv()` 读取即报错；排除带子模式构造（`new XxxDisabler(...)`、`new GlowESP(...)`）和 supplier 的容器型设置。
- 首版扫描出 42 条，逐条核对全是误报（Disabler/AntiBot 的子模式开关、SessionStats/ESP 的模式容器），已修正规则；当前 0 命中。
- 仅脚本变更；Java 8 隔离 classpath `ok=8243 / other=0`；`check_jar` 641/0，八道门禁全通过。

## 2026-12-12 — 性能：PingRaven / WaterMarkMyau 每帧 ping 查询（B24.8）

- `PingRaven`：每帧 `getNetHandler().getPlayerInfo(uuid)` + `String.valueOf` + 拼接 → 改 500ms 刷新缓存，字体提为字段。
- `WaterMarkMyau`：每帧查 ping + 拼接 `Axtroxx [x FPS] [y ms]` → 改 300ms 刷新缓存。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 深度检查修复：BlockPlacementFix 内部包重入事件（B24.7）

- `BlockPlacementFixComponent` 在 PacketSendEvent 内用 `PacketUtil.send(new m())` 发送内部补丁包；`send` 会再次触发事件总线，导致 Blink/NoFall/Velocity 等模块对内部合成包重复处理（扣包、改 onGround、改包字段）。
- 改为 `sendNoEvent`（绕过事件）。`GrimInventoryMoveDisabler` 的同类 `send` 是有意设计（`resending` 标志 + STOP→原包→START 顺序），保留。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 性能：最后两处每帧 String.format（B24.6）

- `WatchdogTPAura` 的 `String.format("Target: %s [%d%%]", name, pct)` → 按 (name.hashCode, pct) 缓存字符串。
- `NovolineTargetInfo` 的 `String.format("%.1f%%", d)` → 按十分位缓存。
- 至此 HUD/目标信息类模块的每帧 `String.format` 已全部改为按值缓存（此前已修 6 处）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 深度检查修复：WatchdogSprint 按键未释放 + timer 空判（B24.5）

- `WatchdogSprint` 会 `cgG.setPressed(true)` 模拟疾跑键，`onDisable` 从不释放 → 关闭后角色持续疾跑；补释放，且用 `GameSettings.isKeyDown`（物理输入）判断而非 `KeyBinding.isKeyDown`（被模拟污染的 pressed）。
- `onDisable` 里 `aEg.timer.dzD = 1.0F` 无判空 → 退出时 NPE；补判空。
- 另核对 `EagleBase`（release() 已正确处理）、`LegitWTap`/`SprintResetSlinky`/`HeypixelNoFall`（属每 tick 重设或已处理）。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 深度检查修复：AntiAFK 按键未释放（B24.4）

- `AntiAFK` 会 `setPressed(true)` 模拟前进/左右/跳跃，但无 `onDisable` 还原 → 关闭后角色一直自动走/跳，直到玩家手动按一下对应键。
- 补 `onDisable`：按物理按键状态释放（与 `HoldSneak` 的正规写法一致），并重置计时。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 健壮性：d() 组件查找统一兜底（B24.3）

- `InstanceAccess.d(Class)` 原直接 `Client.a.h().b(type)`；与 `e()` 同理，启动早期 `ComponentManager` 可能为 null。
- 先判空再查，返回 null 由调用方处理。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 健壮性：e() 模块查找统一兜底（B24.2）

- `InstanceAccess.e(Class)` 原直接 `Client.a.g().c(type)`；启动早期或关闭阶段 `Client`/`ModuleManager` 可能为 null。
- 改为先判空再查，返回 null 由调用方处理；一次覆盖全工程 277 处 `this.e(X.class)` 链式调用。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 深度检查修复：TerrainSpeed 查找未判空（B24.1）

- `Animations.onSwingAnimation`：每次挥手动画 `this.e(TerrainSpeed.class)` 后直接 `.isEnabled()`，返回 null 时 NPE。
- `FlyingPacketFixComponent`：`"Bloxd".equals(terrainspeed.mode...)` 先解引用再判空，同样 NPE。
- 两处均加 `!= null` 保护。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — B24.0 大版本轮（汇总 B23.1~B23.9）

满 10 进位的大版本轮，汇总并推送自 B23.0 起全部改动：

- **B23.1** `ChestAuraBase` 每 tick 列表分配 → 复用字段。
- **B23.2** `SamplerDev` 描述串用 AntiAFK 键修复；`check_jar` 新增 `missing_desc_key`。
- **B23.3** `zh_ZH` 补齐 15 个缺失键；`check_jar` 新增 `locale_gaps`。
- **B23.4** `locale_gaps` 放宽到所有语言包，回填 fr/es/tk/sv/pl/ru 共 672 键。
- **B23.5** `check_jar` 新增 `missing_category`（Category 枚举键）。
- **B23.6** FPS/CPS 计数器字体缓存（注意不能用 static final，会循环初始化）。
- **B23.7** `TargetHUDBased` 字体复用，渲染块查找归零。
- **B23.8** `ProtocolFixComponent.onTick` 主菜单 NPE（核心组件）。
- **B23.9** `EntityKillEventComponent` 主菜单 NPE。
- 收尾核查：TickEvent 在主菜单派发（runTick 注入），4 个 TickEvent 监听器全部已判空。
- 构建通过，产物 `AxtroxxNova-B24.0.jar`（102,034,593 B）；Java 8 隔离 classpath `ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 深度检查修复：EntityKillEventComponent 主菜单 NPE（B23.9）

- 退出到主菜单时 `theWorld` 为 null，且不一定派发 `WorldChangeEvent`，`target` 可能残留 → PreMotion 里 `theWorld.loadedEntityList` NPE。
- 加世界空判并顺带清 `target`。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 深度检查修复：ProtocolFixComponent 主菜单 NPE（B23.8）

- `ProtocolFixComponent.onTick` 直接读 `aEg.thePlayer.ticksExisted`，而 `TickEvent` 在**主菜单也会派发**（thePlayer 为空）→ 每次回到主菜单都 NPE；该组件是核心组件，影响面大。
- 已在 onTick 开头加 `thePlayer/theWorld == null` 早退。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 性能：TargetHUD 字体复用（B23.7）

- `TargetHUDBased` 渲染块里 9 次重复 `FontManager.MAIN.a(...)`（HashMap 查找）改用实例字段：复用 `nameFont`/`smallFont`，新增 `healthFont14`/`nameFont16`；渲染块内字体查找归零。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 性能：FPS/CPS 计数器字体缓存（B23.6）

- `FPSCounter` / `CPSCounter` 每帧各 5 次 `FontManager.MAIN.a(20, …)`（HashMap 查找），提为实例字段 `titleFont` / `valueFont` 缓存。
- 注意：不能用 `static final`（会在 `FontManager` 枚举初始化期间触发循环初始化），已改为实例字段。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 工具：check_jar 增加 Category 键门禁（B23.5）

- `scripts/check_jar.py` 新增 `missing_category` 门禁：`Category` 枚举里引用的 i18n 键（`category.*`）必须在语言包存在，否则 GUI 分类名显示原始 key。
- 当前 10 个分类全部命中；核实 `THEME` 实际用 `category.themes`（存在），排除此前“category.theme 缺失”的误判。
- 仅脚本变更；Java 8 隔离 classpath `ok=8243 / other=0`；`check_jar` 641/0，七道门禁全通过。

## 2026-12-12 — 修复：其余 6 个语言包缺键（B23.4）

- 把 `locale_gaps` 门禁从“仅中文”放宽到**所有语言包**后，暴露 fr_FR 90 / es_ES 88 / tk_TK 76 / sv_SE 208 / pl_PL 206 / ru_RU 206 共 672 个缺失键；这些语言的玩家会看到原始 i18n key。
- 全部用 en_US 英文回填（保留已有译文不动）；四+三语言包现全部覆盖 en_US。
- 各语言包内无重复键。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，六道门禁全通过。

## 2026-12-12 — 修复：中文语言包缺键 + locale 门禁（B23.3）

- `zh_ZH.properties` 比 `en_US` 缺 15 个键（ThrowableAura / AutoStuck / AutoMLG / HealthBypass / BlackHoleOrbit / BlockTracker / GhostHand 的名称与描述），中文界面会直接显示原始 i18n key；已全部补齐（0 缺失）。
- `scripts/check_jar.py` 新增 `locale_gaps` 门禁：中文包缺 `en_US` 的键即失败；其它语言允许渐进补齐。
- 顺带核查：所有别名/子模式引用的 i18n 键均存在。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，六道门禁全通过。

## 2026-12-12 — 深度检查修复：SamplerDev 描述串用 + 新增描述键门禁（B23.2）

- `SamplerDev`（已注册）的 `@ModuleInfo.description` 错写成 `module.other.antiafk.description`，GUI 会显示“Prevents you from getting AFK kicked”；改为专属中文描述。
- `scripts/check_jar.py` 新增 `missing_desc_key` 门禁：`description` 引用 `module.*` i18n 键时必须在 `en_US.properties` 中存在；已反向验证（伪造不存在键 → 正确报错 exit=1）。
- 全量核查：641 模块的描述 i18n 键 0 缺失。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0，五道门禁全通过。

## 2026-12-12 — 性能：ChestAura 每 tick 列表分配（B23.1）

- `ChestAuraBase` 的 PreUpdate 每 tick `new ArrayList<>()` 收集候选箱子；改为复用成员列表（`clear()` + 复用）。
- 顺带排查其它每 tick 分配：`OldManager`（未注册的遗留类，跳过）、`AutoTrapAirClient` 等属于低频路径。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0（四道门禁通过）。

## 2026-12-12 — B23.0 大版本轮（汇总 B22.1~B22.9）

本轮为满 10 进位的大版本轮，汇总并推送自 B22.0 起的全部改动：

- **B22.1** 版本号改读 `version.json`（不再硬编码 B20.0）；`LoginMenu` 版本比较健壮化；6 处 UI 除零保护。
- **B22.2** `Module.setEnabled` 按 enable/disable 方向区分失败处理；`ClipAugustus` 切模式导致 timer 卡 100 的修复；`WatchdogFlight`/`WatchdogVelocity` 的 `crd` 残留修复。
- **B22.3** 9 个模块 onEnable 玩家空判。
- **B22.4** 3 处 onDisable 的 gameSettings/timer 空判。
- **B22.5** `Glint` 三处渲染错误（无条件取消 / hue÷255 / hashCode 当颜色）。
- **B22.6** `check_jar` 新增 `dup_setting` / `bad_step` 门禁（含反向验证）。
- **B22.7** `PotionHUDBase` 药水名缓存（语言感知、世界切换清空）。
- **B22.8** `ScoreBoard` 背景色缓存，去掉每帧 `new Color`。
- **B22.9** `check_jar` 新增 `dup_first_alias` 门禁（配置键唯一性）。
- 收尾核查：Render2D 的 `theWorld` 空判 0 缺失、`timer.dzD` 的 enable/disable 配对 0 缺失。
- 构建通过，产物 `AxtroxxNova-B23.0.jar`（102,020,110 B）；Java 8 隔离 classpath `ok=8243 / other=0`；`check_jar` 641/0，三道新门禁全通过。

## 2026-12-12 — 工具：check_jar 增加首别名唯一门禁（B22.9）

- 配置系统以 `@ModuleInfo(aliases)[0]` 作为模块键（`ConfigFile.f()`）；两个模块首个别名相同会让配置互相覆盖。
- 原 `duplicate_aliases` 只检查全部别名，查不出“首别名重复”；新增 `dup_first_alias` 门禁。当前 641 模块 0 冲突。
- 顺带核查：无空别名数组、无 `aliases` 缺失、`other/` 包 category 多样属正常（目录仅作文件组织）。
- 仅脚本变更，产物 102,020,110 B；Java 8 隔离 classpath `ok=8243 / other=0`。

## 2026-12-12 — 性能：ScoreBoard 每帧 Color 分配（B22.8）

- `ScoreBoard` 每帧渲染都 `new Color(theme.rB())`（两次构造），低配机上产生持续 GC 压力。
- 背景色只取决于主题色/`Blur color` 开关，改为缓存：主题 RGB 未变时复用同一 Color；开关关闭时复用固定 `(0,0,0,100)`。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0（dup_setting/bad_step 通过）。

## 2026-12-12 — 深度检查修复：PotionHUD 每帧本地化（B22.7）

- `PotionHUDBase` 每帧对每个药水效果调用 `I18n.format(potion.getName())`（资源查找开销），且 `potion.getName()` 可为 null 会 NPE。
- 改为按 `effectId|amplifier|语言` 缓存显示名，`I18n.format` 外包 try/catch 兜底，缓存上限 256；世界切换时清空缓存。
- 语言参与 key，切语言后不会复用旧译文。
- Java 8 隔离 classpath：`ok=8243 / other=0`；`check_jar` 641/0（dup_setting/bad_step 门禁均通过）。

## 2026-12-12 — 工具：check_jar 增加设置项门禁（B22.6）

- `scripts/check_jar.py` 新增两项静态校验并接入 CI：
  - `dup_setting`：同一模块内两个设置项同名（配置键冲突会互相覆盖）；
  - `bad_step`：`NumberValue` 步长 ≤ 0（GUI 拖不动）或 min > max。
- 已做反向验证：故意写入重名 + step=0 + min>max 的样例，门禁正确报错并以 exit=1 退出；真实代码库当前 0 命中。
- 本轮排除两个误报：JDK 8 的 `java.awt.Color.hashCode()` 实测等于 `getRGB()`（14 处“hashCode 当颜色”不成立，不改）；枚举 `==`/`Boolean == false` 自动拆箱安全。
- 代码无功能变更（仅脚本），产物 102,019,547 B；Java 8 隔离 classpath `ok=8243 / other=0`。

## 2026-12-12 — 深度检查修复：Glint 渲染三处错误（B22.5）

- `Glint`（CustomGlint 实现）发现 3 个真实渲染缺陷：
  - `setCancelled()` 无条件执行 → 非武器物品的原版附魔光效被一并抹掉；改为只有自绘时才取消。
  - 色相除以 255（hue 实际范围 0~360）→ 色相偏移/截断；改为 `/360.0F`。
  - 用 `new Color(HSBtoRGB(...)).hashCode()` 当颜色 int 传给 renderModel → hashCode 不等于 RGB，颜色完全错乱；直接传 `HSBtoRGB` 的 int。
- Java 8 隔离 classpath：`ok=8243 / other=0`，非平台缺失 0；`check_jar` 641/0。

## 2026-12-12 — 深度检查修复：onDisable 空指针（B22.4）

- 退出游戏/切服时关闭模块，以下 3 处 `onDisable` 在 `thePlayer` 为空或 `gameSettings/timer` 已释放时仍解引用，抛 NPE 会中断后续状态还原（资源残留）：
  - `WatchdogPredictionSpeed`：`gameSettings.keyBindJump` 与 `timer.dzD` 无判空；
  - `MatrixDamageFlight`：`timer.dzD = 1.0F` 无判空；
  - `WatchdogSpeed`：Scaffold 分支里 `gameSettings.keyBindJump` 未判 gameSettings。
- 全部补空判；其余 onDisable 经核对已在内部判空。
- Java 8 隔离 classpath：`ok=8243 / other=0`，非平台缺失 0；`check_jar` 641/0。

## 2026-12-12 — 深度检查修复：onEnable 玩家空判（B22.3）

- 9 个模块的 `onEnable` 直接读 `aEg.thePlayer` 坐标/朝向，在主菜单或切服时点开（GUI 里启用、读配置）会 NPE 并被 `setEnabled` catch 吞掉，表现为“点了没反应”：
  `Watchdog6TickSpeed`、`SpinRaven`、`Clutch`、`AirJumpFlight`、`MineLandFlight`、`WatchdogBedWarsTeleport`、`WatchdogLongJump`、`WatchdogPredictiSprint`、`VanillaCrasher`。
- 统一在 onEnable 开头加 `thePlayer/theWorld == null` 早退；确认 `WatchdogPredictiSprint` 提前 return 不会卡死（PreUpdate 每 tick 用 targetYaw 自维护）。
- Java 8 隔离 classpath：`ok=8243 / other=0`，非平台缺失 0；`check_jar` 641/0。

## 2026-12-12 — 深度检查修复：全局状态关闭残留（B22.2）

- `Module.setEnabled`：原先任何异常都按「启用失败」回滚，关闭失败时也会被误处理；改为按方向区分——启用失败才回滚并解绑，关闭失败只记日志（监听已在 superDisable 解绑、enabled 已置 false）。
- `ClipAugustus`：`timer.dzD=100` 只在 IntaveInstant 写、也只在 IntaveInstant 还原；玩家开着模块中途切模式后关闭，timer 永久停在 100。改用 `timerBoosted` 标记启用时是否改过，关闭按标记还原。
- `WatchdogFlight`：`crd=true` 从不复位 → 关闭后永久禁止自动下蹲/掉落。补 onDisable 复位。
- `WatchdogVelocity`：`alwaysCancelVertical` 分支同样写 `crd=true` 未复位，补齐。
- 全局 `crd` 写入审计：6 个写入点现已全部配对复位（Fences / WatchdogCriticals / Timer / WatchdogFlight / WatchdogVelocity / WatchdogJumpComponent 经 Scaffold 生命周期覆盖）。
- Java 8 隔离 classpath：`ok=8243 / other=0`，非平台缺失 0；`check_jar` 641/0。

## 2026-12-12 — 版本号自动同步 + 小屏/后台除零保护（B22.1）

- `Client.VERSION` 此前硬编码 `B20.0`，与 gradle 版本严重脱节；改为读取打包时 expand 的 `version.json`（兜底 `B22.1`），版本号此后自动跟随 `gradle.properties`。
- `LoginMenu` 在线版本比较原用 `Float.parseFloat("B20")`（必抛异常走 catch），改为去前缀 + 整数逐段比较，非法格式安全跳过。
- Android 切后台/窗口最小化时 `displayWidth/Height` 可能为 0，除零得 NaN/Infinity 会让点击坐标失效：
  `MouseUtil`、`dragging/Mouse`、`GuiClicker`、`InventoryClicker`、`InventoryClickerRavenB4`、`ItemScrollerFDPClient` 共 6 处除零改为 `Math.max(1, ...)`。
- Java 8 隔离 classpath 验证：`ok=8243 / other=0`，非平台类缺失 0；`check_jar` 641 注册 / 0 错误。

## 2026-12-12 — 修复：依赖打包收紧（避免遮蔽 MC 自带库）

- B22.0 首发版把 guava/netty/http/commons-io/authlib 一并打进了 jar。这些 MC 1.8.9 启动器本来就提供，
  FML 子优先加载会让 mod 里的版本遮蔽 MC 自带版本，反而可能搞崩网络/渲染层。
- 收紧为「MC 不提供或版本过旧」的最小集：`gson 2.9.0`（代码用 `JsonParser.parseString`，MC 自带 2.2.4 会 NoSuchMethodError）、
  `org.json`、`commons-lang3`（MC 1.8.9 无 lang3）、`javax.websocket`+Tyrus（含 `javax.annotation`/`activation`）、`icu`、`yaml`、websocket SPI。
- 产物 107.7 MB → 102.0 MB。
- **Java 8 隔离 classpath 验证**（只给 mod jar + MC/Forge 库，不给 libraries.jar）：`ok=8243 / other=0`，
  缺失 35 项全为外部平台 API，零项目类缺失；唯一的非平台项 `tyrus.OsgiRegistry` 仅 OSGi 容器使用，客户端路径不触发。

## 2026-12-12 — 关键修复：Windows / Android 无法启动（B22.0 大版本）

朋友反馈「Windows 和安卓用不了」。排查结论：**与平台无关，任何非开发机都会启动即崩**，根因是发布 jar 缺少运行期依赖 + 若干硬崩溃代码路径。

### 1. 发布 jar 缺运行期依赖（决定性根因）
- 开发机靠 `start.sh` 把 `libs/libraries.jar` 放进 classpath 才能跑；别人的 Forge 只加载 `mods/` 里的 jar。
- 发布 jar 此前**完全没有** `org.json`、`javax.websocket`+Tyrus、`com.google.gson`、`commons-lang3/io`、`com.ibm.icu`、`io.netty`、`org.apache.http`、Guava、authlib —— 登录/后端包/字体等路径一律 `NoClassDefFoundError`。
- 修复：`bundleForgeJar` 现在把这些包（含 `META-INF/services/javax.websocket*` SPI）打进 jar。产物 82 MB → 103 MB，字节码全部 ≤ Java 8(52)。
- 校验：`ok=12185 / VERIFY_ERR=0 / LINK_ERR=41`（全为外部平台 API，无项目类错误）。

### 2. 类初始化阶段的硬依赖（try/catch 拦不住）
- `ScriptManager` 静态字段 `new ScriptClassFilter()` 实现 nashorn `ClassFilter` → 缺 nashorn 时**类加载**即失败。
- 修复：nashorn 类型全部改反射持有，`init()` 失败降级为禁用脚本；`Script.load` 空引擎直接跳过。
- `AltSkin.toString()` 无条件调 Batik `JSVGCanvas`（Swing）→ 后端发账号包即崩、安卓必崩。
- 修复：去掉 Batik/AWT，只保留原始串。

### 3. 鉴权失败即杀进程
- `ConstantManager`：`IntegrityGuard` 桩恒 false → `System.exit(1)`+`halt(1)`。
- `BackendPacketHandler`：`IntegrityGuard.V/aMs` 恒 false → `throw SecurityException`。
- `LoginMenu`：HWID/完整性失败 → `System.exit(1)`。
- 修复：以上全部改为只记日志/提示并继续，绝不再退出或抛异常。

### 4. Android / headless（无 AWT）
- 新增 `ClipboardUtil`：剪贴板/打开链接全部 `isHeadless()` 守卫，替换 `LoginMenu`/`TextBox`/`MicrosoftLogin`/`AddSessionIDScreen`/`AddAccountScreen` 的裸 `Toolkit`。
- `FontUtil` catch 加 `Throwable`；`FontManager` TTF 失败回退内置 MC 字体。
- `NotificationUtil` 托盘前判 headless；`Config`/`Script`/`AddLocaltsScreen` 的 `Desktop.open/browse` 前判 headless。
- `Client.init`：Android 不强制 guiScale、`Display.setTitle` 容错；`ForgeHooks` 对 `Client.init` 整体 try，失败退回原版主菜单而非崩游戏。

### 5. Windows 专属路径
- `MachineFingerprint`（wmic）/`ProcessUtil`（tasklist）仅 Windows 调用。
- `MicrosoftLogin.browse` 优先系统默认浏览器（`Desktop`），再退回 exe 路径。
- `ProtectionManager`：`hang()` 由 CPU 空转改为 sleep 循环；Android/无 Unsafe 直接跳过。

## 2026-12-12 — 深度检查修复：补齐剩余 HUD 的 hideGUI 守卫

- 继续扫描 Render2D 监听器，补上两处仍会在 F1 后绘制的模块：`combat/LagBreak`（进度条/圆环可视化）、`movement/Clipper`（剪辑提示文字）；均加 `gameSettings == null || hideGUI` 早退，Clipper 同时补玩家/世界空判。
- 顺带核实：`PlayerESPRavenB4` 的 `disableLighting` 由 `pushAttrib/popAttrib` 平衡，非泄漏；全部 `NumberValue` 默认值均落在 min/max 区间内（0 违规）。
- 构建通过，产物 `AxtroxxNova-B21.1.jar`（86,489,136 B）；`check_jar` 641 注册 / 0 错误 / netty_player_writes=0。

## 2026-12-12 — 深度检查修复：HUD 模块未响应 hideGUI（B21.0 大版本）

- `FPSCounter`、`CPSCounter`、`RadarRaven`、`TargetInfo`、`ScaffoldCounterMoonLight` 的 Render2D 监听器没有检查 `gameSettings.hideGUI`，按 F1 隐藏界面后仍继续绘制（还会继续跑阴影/模糊 shader 队列）。统一加入 hideGUI 早退。
- 构建通过，产物 `AxtroxxNova-B21.0.jar`（86,489,051 B）；`check_jar` 641 注册 / 0 错误 / netty_player_writes=0。
- 本轮为大版本轮：推送 main、打 tag `B21.0` 并发布 Release（含自 B20.1 以来 9 个小版本的全部改动）。

## 2026-12-12 — 深度检查修复：Blink 包队列加硬上限

- `BlinkComponent.packets` 是静态 `ConcurrentLinkedQueue`，只有 dispatch 时 clear；若某个 blink 通道异常不释放，队列会持续增长到内存泄漏。加入 4096 包硬上限，超限丢最旧一包，保持最新状态。
- 顺带复核：`PacketQueueComponent.cQ` 按包类型去重（同类只排一个），天然有界；packet 监听器里没有未包主线程的模块 enable/disable 调用。
- 构建通过，产物 `AxtroxxNova-B20.9.jar`（86,488,606 B）；`check_jar` 641 注册 / 0 错误 / netty_player_writes=0。

## 2026-12-12 — 深度检查修复：StopWatch 跨线程使用

- `movement/phase/WatchdogBlinkPhase`：收包线程 `blinkStopWatch.aX()` 重置、主线程 PreUpdate 读 `T(4000)`，`StopWatch` 内部 `lastMs` 非 volatile，主线程可能看不到重置导致 blink 超时/提前结束；改用 `volatile long gameStartMs` 时间戳。
- `exploit/disabler/AxtroxxBalanceTimerAbuseDisabler`：PacketSendEvent（Netty）里读写 `balanceTimer` 与 `balance`，主线程 `onWorldChange` 也会 reset 同一 StopWatch；把减 50 与 elapsed 累计、reset 全部迁入 `MainThreadUtil.run`。
- 扫描确认其它 StopWatch 字段没有跨线程读写：`CPSCounter.clicks` 与 `AimBacktrack.previousRotations` 均为有上限的 `EvictingList`。
- 构建通过，产物 `AxtroxxNova-B20.8.jar`（86,488,552 B）；`check_jar` 641 注册 / 0 错误 / netty_player_writes=0。

## 2026-12-12 — 工具：check_jar 增加跨线程写门禁

- `scripts/check_jar.py` 新增 `netty_player_writes` 检查：PacketReceive/PacketSend 监听器体内（未包 `MainThreadUtil.run`）出现 `aEg.thePlayer.<field> =` 即失败。当前 0 命中，把前几轮的跨线程修复固化成回归门禁。
- 同时复核 271 个 i18n 模块 key 在 `en_US.properties` 中全部存在；渲染热路径无每帧 `String.format`/集合创建/模块表遍历残留。
- 构建通过（代码无变更，仅版本号/脚本），产物 `AxtroxxNova-B20.7.jar`（86,488,419 B）；`check_jar` 641 注册 / 0 错误 / netty_player_writes=0。

## 2026-12-12 — 深度检查修复：热路径日志刷屏

- `render/targetinfo/CreidaModernTargetInfo`：Render2D 里每个受伤动画帧都 `System.out.println(hurtAnimation)`，控制台 I/O 会直接拖慢帧；删除调试输出。
- `ghost/GuiClicker`：PreMotionEvent 的 catch 每 tick `printStackTrace`，持续异常时刷屏；改为最多 5 秒打印一次。
- 顺带核实 `ChatUtil` 已内置 `isCallingFromMinecraftThread` 归一化（非主线程转 `addScheduledTask`），packet 监听器里的聊天输出无需改动。
- 构建通过，产物 `AxtroxxNova-B20.6.jar`（86,488,419 B）；`check_jar` 641 注册 / 0 错误。

## 2026-12-12 — 新模块：InvCleaner（Augustus）

- 新增 `InvCleaner - Augustus`（第 641 个模块）：打开背包时按“同类最优”清理武器/工具/护甲/弓，比较逻辑直接复用 `ItemUtil`（附魔锋利/效率/保护/Power、材质效率、护甲值）。
- 只处理 9..44 格物品栏与快捷栏，护甲槽与当前手持槽不动；每 `Delay` tick 丢一件，避免一次刷屏与误操作。
- 设置：`Delay`（默认 3）、`Only In Inventory`（默认开，只在背包界面整理）。
- 构建通过，产物 `AxtroxxNova-B20.5.jar`（86,488,370 B）；`check_jar` 641 注册 / 0 别名冲突 / 0 错误。

## 2026-12-12 — 深度检查修复：跨世界残留目标引用

- 扫描所有在渲染阶段使用缓存 `EntityLivingBase/EntityPlayer` 的模块，发现 7 处只判空、不校验世界/死亡的引用：`LegitReach`（2D/3D）、`WatchdogTPAura`（2D）、`TeleportAura`（3D）、`WatchdogVelocity`（3D）、`VulcanVelocity`（3D）、`TargetInfo`（2D）、`TargetStrafe`（2D/3D）。
- 统一追加 `target.worldObj == aEg.theWorld`（TPAura 同时加 `!isDead`），切世界后旧实体不会继续画虚影/命中回溯框/强制第三人称或圆环；`TargetStrafe` 在渲染发现跨世界目标时直接清空引用。
- 顺带核实 `WatchdogJumpSprint.onDisable` 已把 `timer.dzD` 复位为 1.0，无需改动。
- 构建通过，产物 `AxtroxxNova-B20.4.jar`（86,485,990 B）；`check_jar` 640 注册 / 0 错误。

## 2026-12-12 — 深度检查修复：AimBacktrack 攻击与 MatrixNoFall 计时器回主线程

- `ghost/AimBacktrack`：PacketSendEvent 在 Netty 线程里做射线检测、派发 AttackEvent 并调用 `playerController.attackEntity`（世界读 + 发包 + 动画）。整段迁入 `MainThreadUtil.run`，主线程内重新校验玩家、`objectMouseOver` 与 `attacked` 标志，避免跨线程攻击与世界状态竞争。
- `player/nofall/MatrixNoFall`：PacketSendEvent 在 Netty 线程写全局 `aEg.timer.dzD = 0.5F`，与主线程 tick 读 timer 竞争；改为 `MainThreadUtil.run` 内写，包结构改动（`aO = false` + 补发 onGround 包）保持在包线程即时完成。
- 构建通过，产物 `AxtroxxNova-B20.3.jar`（86,485,613 B）；`check_jar` 640 注册 / 0 错误。

## 2026-12-12 — 深度检查修复：Netty 写、主线程读的模块状态加 volatile

- 扫描全部模块的 PacketReceive/PacketSend 监听器（Netty 线程）与其他事件监听器（主线程）的共享字段，命中 51 个文件、87 处：
  - Velocity/BackTrack/KnockbackDelay 家族：`knockback`、`deadline`、`holding`、`active`、`flushRequested`、`lastSentX/Y`、`legitReset` 等；
  - Flight/LongJump/Phase 家族：`blinking`、`pendingVelocity`、`teleported`、`boosting`、`restoreMotion`、`savedMotionX/Y/Z`、`readyToTeleport`、`stage`、`started` 等；
  - Player/Scaffold/Jesus/NoFall 家族：`pendingGroundSpoof`、`pendingPickup`、`voidFalling`、`holdSneak`、`state` 等；
  - Misc/Render：`sentAt`、`pendingTeleport`、`murderer`、`label`、`lastHit`、`enemy` 等。
- 统一加 `volatile` 保证跨线程可见性（boolean/int 赋值本身原子；long/double/引用也避免撕裂）；不改变任何逻辑。
- 构建通过，产物 `AxtroxxNova-B20.2.jar`（86,485,357 B）；`check_jar` 640 注册 / 0 错误。

## 2026-12-12 — 首次 GitHub Release（B20.1）

- Release `B20.1` 已发布：https://github.com/NeverCodless/AxtroxxNova/releases/tag/B20.1 ，资产为 `AxtroxxNova-B20.1.jar`（86,485,293 B）与 `CHANGELOG.md`。
- `scripts/release.py` 修复 SSH remote 解析（`git@github.com:owner/name.git` 之前被剥掉域名导致无法定位仓库）。
- 发布环境注意：本机 Python 3.15 自带 CA 链缺失，调用 API 需 `SSL_CERT_FILE=/etc/ssl/cert.pem`；`github.com` 网页登录在当前网络下超时，Release 走 `api.github.com` + PAT 正常。

## 2026-12-12 — 版本命名与发布节奏调整

- 版本格式从 `B20.0-forge.1` 迁移为 `AxtroxxNova-B<大版本>.<小版本>`：当前 `B20.1`。
- 规则：小版本 0~9，每轮 +1；满 10 归 0 且大版本 +1（`B20.9` 的下一轮是 `B21.0`）。
- 发布节奏：每轮只本地构建 + 本地 commit；**只有进入新大版本（每 10 轮）才 push GitHub / 打同名 tag / 发 Release**。
- 唯一版本来源 `gradle.properties` 的 `version`，新增 `scripts/version.py`（`bump` / `jar` 子命令）；`publish.sh`、`release.sh`、`release.py`、`make_notes.py`、`check_jar.py`、CI workflow 全部改为动态读取版本。
- 构建通过，产物 `AxtroxxNova-B20.1.jar`（86,485,293 B）；`check_jar` 640 注册 / 0 错误。

## 2026-12-12 — 深度检查修复：渲染线程每帧 String.format

- 审计 6 个 HUD/战斗模块的 Render2D/Render3D 监听器，发现 `SpeedometerAugustus`、`BreakIndicatorAugustus`、`BridgeInfoRavenB4`、`AutoBlockInMyau`、`TargetHUDBased`、`DamageNumbers` 在每帧渲染里调用 `String.format` 或 `EntityLivingBase.getName() + "xxx"`；
- 已统一改为按“百分位/十分位/整数值”缓存格式化结果（值不变则复用）；`DamageNumbers` 把伤害文本移到 `Popup` 构造时一次性生成；
- 构建通过，产物 86,483,591 B；`scripts/check_jar.py` 仍 640 注册 / 0 别名冲突 / 0 越界 / 0 非法默认值 / 0 缺失 @ModuleInfo。

## 2026-12-12 — 深度检查修复：NoFallAugustus Verus 分支 Netty→主线程清零 fallDistance

- `player/NoFallAugustus`：PacketSendEvent 在 Netty 线程上直写 `fallDistance`；Verus 分支里 `packet.setOnGround(true)` 后面紧跟 `fallDistance = 0.0F` 也在 Netty 线程。改为 `MainThreadUtil.run` 里做清零，lambda 内再用 entityId 复核防止玩家被切世界。
- 顺带修掉 `sendNaN()` 末尾的冗余 `fallDistance = 0.0F`（主调方 PacketSendEvent 里已经统一走主线程清零）。
- 构建通过，产物 86,485,298 B；`scripts/check_jar.py` 仍 640 / 0 错误。

## 2026-12-12 — 深度检查修复：Netty→主线程状态同步（WTap + Grim/MMC Velocity）
- 紧跟上一轮 Netty 线程写玩家字段，继续扫“同一模块字段被 Netty 线程写、主线程读”的竞争点：
  - `combat/WtapMyau`：PacketSendEvent（Netty）原来直接写 `active / stopForward / delayTicks / durationTicks / lastAttack`，MoveInputEvent（主线程）读/写同一批字段；全部迁到 `MainThreadUtil.run`，Netty 线程只抓 `entityId / now / currentlyActive / gap` 标量。
  - `combat/velocity/MMCVelocity`：`receivedVelocity` 在 Netty 写、主线程 PreMotionEvent 读，加 `volatile`。
  - `combat/velocity/GrimVelocity`：`movementFrozen / dj / flushing / rotating / dk` 全部加 `volatile`；heldPackets 本来用 ConcurrentLinkedQueue 已经安全。
- 构建通过，产物 86,485,102 B；`scripts/check_jar.py` 仍 640 注册 / 0 错误。
- 剩余同类风险：`VelocityReverseAugustus/CustomAugustus/WaterAugustus` 在 Netty 线程里直接改 packet 字段（motionX/Y/Z），这是协议包对象跨线程写但 packet 只在同一 Netty pipeline 上被后续事件看到，竞态窗口极低；暂保留。

## 2026-12-12 — 深度检查修复：Netty 线程写玩家位置/速度（Tower + Flight）

- 紧跟上轮 HurtCamera，再修三个 scaffold tower + flight 的 packet 线程写玩家字段：
  - `player/scaffold/tower/NormalTower`：原 PacketSendEvent Netty 线程写 `thePlayer.motionY = -0.0784`；改为在 Netty 线程抓 entityId、位置、motionY 标量、BlockPos 坐标分量，真正的 motionY 钳制放到 `MainThreadUtil.run` 里。
  - `player/scaffold/tower/MMCTower`：原 PacketSendEvent Netty 线程同时写 `cgG.pressed=false`、`setSprinting(false)`、`motionY=0.42`；全部迁回主线程。
  - `movement/flight/MatrixHighJumpFlight`：S08 回 `restoreMotion=true` 后，C06 的 PacketSendEvent 原来在 Netty 线程里直接恢复 `motionX/Y/Z`；改为在主线程 PreMotionEvent 里统一恢复，packet 监听器只做模块字段快照。
- 构建通过，产物 86,484,788 B；`scripts/check_jar.py` 仍 640 注册 / 0 错误。
- 剩余同类风险：`AxtroxxBalanceTimerAbuseDisabler`（位置）、`Grim191181Flight`（motion/fallDistance，已经是主线程事件，安全）、`NoFallAugustus`（只改包 C03 字段）；下一轮继续扫。

## 2026-12-12 — 深度检查修复：Netty 线程写玩家字段

- 审计 packet 监听器：约 130+ 处 PacketReceive/ PacketSend 事件体里写 `aEg.thePlayer.xxx` 或模块可变字段，其中 `HurtCamera` 最危险：
  - S12 速度包 Netty 线程进来，直接写 `attackedAtYaw`；主线程 `onDisable` 也在写同字段，数据竞争下会出现撕裂伤害角度。
- 修复：`render/HurtCamera` 把 `attackedAtYaw` 计算放进 `MainThreadUtil.run`，只把标量（motionX/Z、yaw、intensity）在 Netty 线程捕获传进去；主线程 lambda 再取玩家实体号对一下，防止 world-switch 后的陈旧实体引用。
- 构建通过，产物 86,483,967 B；`scripts/check_jar.py` 仍 640 注册 / 0 错误。
- 剩余同类风险：`AxtroxxBalanceTimerAbuseDisabler`、`MatrixHighJumpFlight`、`Grim191181Flight`、`NoFallAugustus` 等也在 PacketSendEvent 里写玩家位置/速度/高度字段，建议下一轮集中修。

## 2026-12-12 — 深度检查修复：onEnable/onDisable 裸解引用

- 全局审计 onEnable/onDisable，锁定 6 处最危险的 null 解引用：
  - `GodMode` onEnable 直接 `aEg.thePlayer.pl`，空玩家时 NPE；
  - `WatchdogFlyDisabler` onEnable 直接 `setPosition`；
  - `FreeCam` onEnable 读 `thePlayer.posX`、`gameSettings.cgG`；
  - `FreeLook` onEnable 读 `gameSettings.thirdPersonView`、`thePlayer.pl`；onDisable 也没 null-guard；
  - `Ambience` onDisable 直接 `theWorld.setRainStrength` 等；
  - `LongJump` onEnable 读 `thePlayer.ticksExisted`、onDisable 读 `timer.dzD`。
- 统一加入口 guard（`aEg.thePlayer == null` / `aEg.theWorld == null` / `aEg.gameSettings == null` / `aEg.timer == null` 就 return 或跳过相应字段）；已有 guard 的（NoClip、SpinBot）保持原样。
- 构建通过，产物 86,483,678 B；`scripts/check_jar.py` 仍 640 注册 / 0 错误。## 2026-12-12 — 文档：移植清单补齐

- `docs/PORTING_STATUS.md` 补入 ThrowRod，并写明“仅静态/构建验证、未实机启动”的验证状态。无代码/产物变更（86,482,205 B）。

## 2026-12-12 — 工具：check_jar 校验 @ModuleInfo

- `scripts/check_jar.py` 新增：注册类必须存在且带 `@ModuleInfo`（缺失会让 UI/配置序列化出错）。当前 640/640 通过；
  CI 随构建自动执行。无代码/产物变更（86,482,205 B）。

## 2026-12-12 — ThrowRod 补队伍/机器人过滤

- `ThrowRod - Augustus`：新增 Teams（默认开，跳过队友）与机器人过滤，与 AutoRod 等瞄准模块一致，避免钓队友。
- 构建通过，产物 86,482,205 B；ok=5617 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 工具：check_jar 增加设置项静态校验

- `scripts/check_jar.py` 现同时校验：注册类打包、别名冲突、`BoundsNumberValue` min>max、`ModeValue` 默认值不在子模式内；
  当前 640 注册 / 0 冲突 / 0 越界 / 0 非法默认值，CI 随构建自动执行。无代码/产物变更（86,481,892 B）。

## 2026-12-12 — 深度检查修复：BedNuker 误清方块

- `BedNuker - Myau`：破除完成后只按“非空气”就 setBlockToAir，若期间目标被替换成其它方块会误清；收紧为仍是床才清。
- 构建通过，产物 86,481,892 B；ok=5617 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：MurdererFinder 静态初始化

- `MurdererFinder - Augustus`：凶器表原在 static 块里直接取 Items 字段，若模块类在 Items 注册完成前加载会不安全；
  改为惰性构建（首次 tick 才建表）。构建通过，产物 86,481,893 B；ok=5617 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：模式名用 == 比较

- 全树把 `ModeValue ... .getName() == "X"` / `!=` 的字符串恒等比较改为 `equals`（WatchdogSpeed 9 处、VulcanSpeed 1 处）。
  这类写法依赖字面量驻留，一旦模式名来自配置/拼接就会失效。
- 构建通过，产物 86,481,789 B；ok=5617 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：GoldSpawnTimer 陈旧计时

- `GoldSpawnTimer - Augustus`：对局结束但未切图时计时不会停；加 15 分钟上限兜底（参考靠记分板判断，本工程无该基建）。
- 构建通过，产物 86,481,782 B；ok=5617 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查优化：TNTDangerZone 每帧建列表

- `TNTDangerZone - FDPClient`：Render3D 每帧 `getEntities(class, lambda)` 会新建列表与谓词；改为直接遍历 loadedEntityList + instanceof/距离判断。
- 构建通过，产物 86,481,759 B；ok=5617 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 新增移植 ThrowRod（Augustus 核心）

- `ThrowRod - Augustus`（`combat/ThrowRodAugustus`，Category.COMBAT）：KillAura 有目标且在范围内时，静默 C09 切鱼竿槽 →
  C05 朝目标 look → C08 使用鱼竿 → C09 切回，全部 sendNoEvent；保留 Range/Predict/Cooldown，参考的 humanize/随机延迟未复刻。
- 注册 640；构建通过，产物 86,481,832 B；校验 ok=5617 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 文档：移植状态清单

- 新增 `docs/PORTING_STATUS.md`：近期新增模块清单 + 因渲染钩子/基建/安全策略跳过的模块及原因；README 加入链接。
  无代码/产物变更（86,478,617 B）。

## 2026-12-12 — 深度检查优化：PlayerESP 彩虹色复用

- `PlayerESP - RavenB4`：彩虹模式下每个玩家每帧都 `Color.getHSBColor`；改为每帧只算一次并传入，减少重复分配。
- 构建通过，产物 86,478,617 B；ok=5616 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 补齐 PotionEffects 的标题行

- `PotionEffects - Myau`：参考列表顶部有 "Potions" 标题，移植时漏掉；补标题行并计入面板宽高。
- 构建通过，产物 86,478,586 B；ok=5616 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 补齐 Line 的 Aura 线宽设置

- `Line - Augustus`：参考有独立的 aura 线宽，移植时误用固定 2.0；补 `Aura Line Width`(0.1~4.0) 并接入渲染。
- 构建通过，产物 86,478,549 B；ok=5616 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：TargetStrafe 视角还原

- `TargetStrafe`：强制第三人称后关闭/切图/目标消失时一律把视角置回 0，会覆盖玩家原本的 F5 视角；
  改为记录强制前的 thirdPersonView 并在三条释放路径还原。构建通过，产物 86,478,464 B；ok=5616 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：跨世界实体集合残留

- `AntiFireball - RavenB4`（fireballs）与 `AutoL - LeaderClient`（attacked）持有按世界实体引用，切图时只清 onDisable 不清集合；
  补 `WorldChangeEvent` 清空，避免旧世界实体引用残留。构建通过，产物 86,478,412 B；ok=5616 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 工具：check_jar 增加别名冲突校验

- `scripts/check_jar.py`：注册类打包检查之外，新增 `@ModuleInfo` 数组别名唯一性校验；当前 639 注册、0 冲突（560 个显式别名）。
  CI 会随构建自动执行该检查。无代码/产物变更（86,478,184 B）。

## 2026-12-12 — 新增移植 MurdererFinder（Augustus）

- `MurdererFinder - Augustus`（`player/MurdererFinderAugustus`，Category.PLAYER）：扫描在场玩家手持物，
  命中 Hypixel MM 凶器物品集合（含染料）即记为凶手，首次发现可选播放提示音（香草 random.orb 替代自带资源，音量 0~100 映射）；
  参考的授权时间戳校验未复刻。`Items.cooked_beef` 在此混淆 jar 不存在，改用物品 id 364。
- 注册 639；构建通过，产物 86,478,184 B；校验 ok=5616 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：PotionEffects 清空延迟

- `PotionEffects - Myau`：效果全部消失时，由于 5 tick 刷新节流会继续画最多 250ms 的旧行；改为空集合立即清空。
- 构建通过，产物 86,474,694 B；ok=5615 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：PlayerESP 血条朝向

- `PlayerESP - RavenB4`：血条此前固定在 +Z 平面，从侧面看不见；改为绕 Y 轴跟随相机朝向（billboard）。
- 构建通过，产物 86,474,660 B；ok=5615 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：聊天包组件判空

- `PartySpammer` / `KillMessage` / `GoldSpawnTimer`：直接调用 `c.getChatComponent().getXxx()`，
  异常服务端可发组件为 null 的聊天包导致 NPE；补 component 判空后跳过。
- 构建通过，产物 86,474,599 B；ok=5615 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：TntESP 未遵循 F1 隐藏 GUI

- `TntESP - Augustus`：伤害文本在 F1（hideGUI）下仍绘制；补 hideGUI 判定（其余 3D 爆炸球不受影响）。
- 构建通过，产物 86,474,487 B；ok=5615 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 工具：一键发布脚本

- 新增 `scripts/publish.sh`：构建 → 复制 dist → 生成 release notes → 校验注册类 → 提交推送 → 移动 tag →（有认证时）发/刷 Release。
  无代码/产物变更（86,474,425 B）。

## 2026-12-12 — 深度检查优化：PotionEffects 图标缓存

- `PotionEffects - Myau`：每次刷新都会给每个效果 new ItemStack 图标，改为按 meta 缓存复用。
- 构建通过，产物 86,474,425 B；ok=5615 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 工具：Release 说明自动生成

- 新增 `scripts/make_notes.py`：从 CHANGELOG 最新两条 + 当前注册数/产物大小生成 `dist/release-notes.md`；
  `scripts/release.sh` 发布前自动调用（跳过「当前快照」段）。无代码/产物变更（86,474,154 B）。

## 2026-12-12 — 深度检查优化：ChestESP 每帧列表复制

- `ChestESPBase`：Render3D 每次渲染都复制整份 `loadedTileEntityList`；渲染与修改同在主线程，改为直接遍历，去掉每帧分配。
- 构建通过，产物 86,474,154 B；ok=5615 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查优化：BedPlates 床图标复用

- `BedPlates`：未保护/不完整床位每次渲染都 `new ItemStack(Items.bed)`，改为静态复用同一 ItemStack；
  构建通过，产物 86,474,255 B；ok=5615 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 新增移植 PlayerESP（RavenB4，非着色器部分）

- `PlayerESP - RavenB4`（`render/PlayerESPRavenB4`，Category.RENDER）：玩家 Box/2D/脚下环 + 血条；支持队伍色（解析计分板颜色前缀）、
  彩虹、受击变红、显示隐身、渲染自己、线宽。参考的 Outline/Glow 轮廓依赖 Framebuffer/GlowShader 后处理，未复刻。
- 注册 638；构建通过，产物 86,474,210 B；校验 ok=5615 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 文档一致性

- `docs/OVERVIEW.md` 基准数字与模块列表对齐当前构建（637 模块、ok=5614、含 GoldSpawnTimer）。无代码/产物变更（86,468,401 B）。

## 2026-12-12 — 新增移植 GoldSpawnTimer（Augustus）

- `GoldSpawnTimer - Augustus`（`render/GoldSpawnTimerAugustus`，Category.RENDER）：解析 BedWars 德语开局消息
  「Die Runde beginnt!」，HUD 显示金锭刷新倒计时（公式与参考一致），支持 X/Y、缩放、背景与颜色。
  参考启用时会自动发 /language german，本工程不改客户端语言，仅识别该德语消息（英文服不触发）。
- 注册 637；构建通过，产物 86,468,401 B；校验 ok=5614 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — CI：GitHub Actions 构建与校验

- 新增 `.github/workflows/build.yml`：push/PR 时用 JDK17 跑 `bundleForgeJar`，再用 `scripts/check_jar.py` 校验 636 个注册类都在 jar 中，
  并上传 jar 作为 artifact。首次运行已通过：https://github.com/NeverCodless/AxtroxxNova/actions/runs/48835433688 。无代码/产物变更（86,464,470 B）。

## 2026-12-12 — 工具：jar 模块完整性检查

- 新增 `scripts/check_jar.py`：解析 ModuleManager 的注册列表，逐类确认对应 class 已打进 jar（当前 636/636，impl 类 1020）。
- 本轮验证结论：注册类无遗漏；无代码/产物变更（86,464,470 B）。

## 2026-12-12 — 深度检查修复：PotionExtender 并发修改

- `PotionExtender`：遍历 `getActivePotionEffects()` 的同时 `removePotionEffect`，触发 ConcurrentModificationException；
  改为遍历副本。构建通过，产物 86,464,470 B；ok=5613 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查优化：HUD 字体缓存

- `OldNotification` / `PotionEffects`：字号固定却每帧走 `FontManager.MAIN.a(14, REGULAR)` 的 map 查找；改为惰性缓存 Font 引用。
- 构建通过，产物 86,464,435 B；ok=5613 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：药水 ID 越界（AutoPot / PotionEffects）

- `AutoPot - Augustus`：`All Positive` 分支直接 `potionTypes[id]`，服务端下发越界 id 会崩；加范围校验。
- `PotionEffects - Myau`：列表构建同样加 id 范围校验，越界直接跳过。
- （PotionHUD/ModernInterface 已有同类边界，未改。）构建通过，产物 86,464,302 B；ok=5613 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：AutoUse 药水 ID 越界

- `AutoUse - Augustus`：`Potion ID` 配置可手改越界，`hasPotion()` 直接 `potionTypes[id]` 会数组越界；
  加范围与 null 校验，未知/越界 ID 视为无该效果。构建通过，产物 86,464,234 B；ok=5613 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：OldNotification 条目无界增长

- `OldNotification - Augustus`：Render2D 不派发时（无世界/隐藏 GUI）通知条目不会被清理，反复开关会持续累积；
  在 ModuleToggleEvent 里顺手修剪过期条目并限制 8 条上限。
- 构建通过，产物 86,464,192 B；ok=5613 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：NoClip 空指针

- `NoClip`（Block 模式）：PreUpdate 里直接解引用 `aEg.objectMouseOver`，切世界/首 tick 该值可能为空；
  补 objectMouseOver、playerController、theWorld 判空。构建通过，产物 86,464,013 B；ok=5613 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 工具：免 gh 的 Release 直传

- 新增 `scripts/release.py`：用 `GITHUB_TOKEN` 直接调 API 创建/刷新 Release，并上传 `dist/` 里的 jar 与 CHANGELOG；
  `scripts/release.sh` 在 gh 不可用时自动回退到它。README 已补充说明。无代码/产物变更。

## 2026-12-12 — 深度检查优化：PotionEffects 重建频率

- `PotionEffects - Myau`：文本含倒计时，但每 tick 重建整表没必要；改为每 5 tick（250ms）刷新一次并复用缓冲列表，
  减少每 tick 分配与排序。构建通过，产物 86,463,987 B；ok=5613 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 文档：仓库内项目概览

- 新增 `docs/OVERVIEW.md`（Forge 口径）：构建/运行、目录、模块与事件系统、混淆映射要点、移植状态、验证基准、新增模块流程；README 加入链接。无代码变更，产物不变（86,463,913 B）。

## 2026-12-12 — 新增移植 PotionEffects（Myau）

- `PotionEffects - Myau`（`render/PotionEffectsMyau`，Category.RENDER）：药水效果列表 HUD，图标（普通/喷溅）+ 名称与等级 +
  剩余时间，支持背景不透明度、X/Y 偏移、文本/图标开关；文本与图标每 tick 缓存，Modern 字体模式无等价实现未复刻。
- 注册 636（Forge 单栈）；构建通过，产物 86,463,913 B；校验 ok=5613 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查优化：PartySpammer 每 tick 列表复制

- `PartySpammer - Augustus`：onTick 原先每 tick `new ArrayList<>(玩家列表)` 只为取 size，改为直接读 live map 规模，
  真正发送前才按需填充 pending，消除每 tick 分配。
- 构建通过，产物 86,459,053 B；校验 ok=5611 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：timer.dzD 未复位的 32 个模块

- 全树扫描“写 `aEg.timer.dzD` 但 onDisable 未复位”的模块，补 32 处复位（含 TimerRange Slinky 冻结到 0.0、
  VerusSpeed 2.1/0.9、MiniBloxFlight 0.2、LegitSpeed 1.004、PolarSpeed 1.009、MMCFlight 0.1 等），
  避免关闭模块后全局 tick 倍率被永久改掉。Step/NoFall/Phase/Jesus/TerrainSpeed 子模式已有父模块复位，重复设置无副作用。
- `MiniBloxFlight` 同时删掉 onDisable 里遗留的 0.2F 写入（复位为 1.0）。
- 构建通过，产物 86,459,098 B；校验 ok=5611 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：OldNotification 堆叠出屏

- `OldNotification - Augustus`：默认 Y=100 在屏幕底部，多条通知向下堆叠会画出屏幕；
  改为向上堆叠并夹在屏幕内。构建通过，产物 86,458,193 B；ok=5611 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：Translator 跨线程聊天

- `Translator`：翻译请求仍在后台线程执行，但翻译结果的聊天组件构建与 `addChatMessage` 移到主线程
  （`MainThreadUtil.run`，并在主线程判空 thePlayer），避免与渲染线程同时改 GuiNewChat；网络/解析异常改为吞掉不抛。
- 构建通过，产物 86,458,175 B；校验 ok=5611 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 新增移植 AquaMessenger（Augustus）+ OldNotification 并发修复

- `AquaMessenger - Augustus`（`other/AquaMessengerAugustus`，Category.PLAYER）：启用后首个有效 tick 在本地聊天发一次
  安全提示「Attention: chat messages are unsecure!」。
- `OldNotification - Augustus`：通知列表改为 `CopyOnWriteArrayList`，模块在 Netty 线程自关触发 ModuleToggleEvent 时不会与渲染线程冲突。
- 注册 635（Forge 单栈）；构建通过，产物 86,457,966 B；校验 ok=5611 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 新增移植 OldNotification（Augustus，Basic 样式）

- `OldNotification - Augustus`（`render/OldNotificationAugustus`，Category.RENDER）：模块开关时在屏幕滑入通知，
  支持左右、Y 百分比、淡入/停留/淡出时长与颜色；参考的 Windows（系统托盘）模式不复刻。
- 注册 634（Forge 单栈）；构建 `bundleForgeJar` 通过，产物 86,456,518 B；校验 ok=5610 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-12 — 深度检查修复：Water Bucket（RavenB4）

- 切槽放水/收回后补 `syncCurrentPlayItem()`，否则服务端仍按旧槽处理，放水可能失败或误用物品。
- `use()` 成功右键后补 `sendUseItem`，与参考一致，确保服务端登记物品使用。
- 构建：`bundleForgeJar` 通过，产物 86,451,862 B；校验 ok=5608 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-11 — 安全修复：移除硬编码微软 OAuth 密钥

- `MicrosoftLogin`：移除 6 处硬编码的 Azure AD 客户端密钥，改为从环境变量 `AXTROXX_MS_CLIENT_SECRET`
  或 JVM 参数 `-Daxtroxx.msClientSecret=...` 读取；未提供时微软登录不可用。
- 仓库只保留 Forge 版；本次同步重写尚未推送的本地提交，使密钥不进入 Git 历史。
- 构建：`bundleForgeJar` 通过，产物 86,451,776 B；校验 ok=5608 / VERIFY_ERR=0 / LINK_ERR=35。

## 2026-12-11 — 新增移植 PartySpammer（Augustus）

### 新增模块

- `PartySpammer - Augustus`（`player/PartySpammerAugustus`，Category.PLAYER）：移植自 Augustus `PartySpammer`。
  - 批量向在线玩家发 `/party invite`（按 Invite Delay 换算的 tick 间隔），间隔轮发 `/party leave`；名字需符合 MC 规则（3~16 位、无 §/#/空格），排除自己与好友（`FriendManager`）。
  - Hide Party Message：收包线程直接取消含 `Party/party` 的聊天。
  - 参考的 `getPlayerInfoMap2` 在本 jar 用 `getPlayerInfoMap`；`/report` 类恶意批报模块（Lag/AutoReport）按安全策略不移植。

### 校验

- 双栈注册 633/633（PARITY_OK）；`PartySpammerAugustus.java` 两栈逐字节一致；Forge jar 含类。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5608 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

## 2026-12-05 — 深度检查轮（近 8 个新模块全量审计 + Spammer 间隔修正）

### 修复

- `Spammer - Augustus`：原实现每 tick 用 `tickDelay.wo()`（区间下界）判定发送间隔，间隔固定为下界，偏离参考的随机区间。改为维护 `currentDelay`，启用/切世界/每次发送后用 `MathUtil.l(wo, wA)` 重新取随机间隔，与参考的 RandomizedRangeSettings 行为一致。

### 审计结果

- 对近 8 个新增模块（ExploitFixer/Line/Model/Spammer/KillMessage/TntESP/FastUse/SpeedMine）逐项检查：
  - 取值全部有引用；NumberValue/BoundsNumberValue 边界无反向、无默认越界；ModeValue 默认值均在子模式内；alias 无重复。
  - `wv()` 随机值没有被误当作固定阈值使用（8 个模块均未使用 wv）。
  - PacketReceiveEvent 监听器内无 Netty 线程写玩家状态/发送聊天的越权路径；ExploitFixer 的取消/回包均在事件层，聊天提示经 MainThreadUtil 回主线程。
- 审计脚本初期对 Spammer/KillMessage 报 REVERSED，经核实为脚本把 BoundsNumberValue 的 `lower/upper` 参数误当成 `min/max`（其构造为 7 参数），实际值设置正确。

### 校验

- 双栈注册 632/632（PARITY_OK）；`SpammerAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5607 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

## 2026-12-05 — 新增移植 ExploitFixer（Augustus，客户端崩溃防护）

### 新增模块

- `ExploitFixer - Augustus`（`exploit/ExploitFixerAugustus`，Category.EXPLOIT）：移植自 Augustus `ExploitFixer` 的 packet 级防护：
  - 粒子（数量/速度超限）、速度（三轴超限）、爆炸（强度/三轴超限）、降雨（状态 7/8 强度超限）、烟花（爆炸数超限）、资源包 `level://` 路径穿越（含 `..` 即取消并回 FAILED_DOWNLOAD）、超坐标传送（X/Z/Y 绝对值 >305000 时回发 C06 保持原位并吞掉 S08）、断开连接（Hycraft）与结尾屏（状态 4）、演示屏（状态 5 + `mob.bat.death` 音效）。
  - 本 jar 混淆适配：S19 实体状态 = `net.minecraft.network.play.server.ab`，S40 断开 = `bt`；S2B 的 value 用 `func_149137_d()`，S27 运动分量用 `func_149144_d()/func_149147_e()/func_149149_c()`；资源包 debug 的 `getCanonicalPath()` 受检异常拆到 helper 先算，聊天提示回主线程。
  - 参考的 AIMoveSpeed/Sign/ItemReading/FallingBlock/DataWatcher 依赖其私有混合钩子，本项目无对应事件，未复刻（已在类注释记录）。

### 校验

- 双栈注册 632/632（PARITY_OK）；`ExploitFixerAugustus.java` 两栈逐字节一致；Forge jar 含类。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5607 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

### 风险 / 未实机验证

- 未实机：防护阈值默认沿用参考（粒子 700、速度 100、爆炸 100、降雨 100、烟花 250）；速度/爆炸阈值在参考的正向比较上加了绝对值判断，负向超限也拦截。

## 2026-12-05 — 新增移植 Spammer（Augustus 变体）

### 新增模块

- `Spammer - Augustus`（`other/SpammerAugustus`，Category.PLAYER）：移植自 Augustus `Spammer`。
  - 随机 Tick 间隔轮换发送多条消息（Message 1..3），支持 `#player`（优先从未用过的在线玩家名中随机取）与 `#random`（随机后缀）占位符。
  - Random Mode：RandomNumbers（10^9~10^14 随机整数）或 RandomAlphanumeric（8~15 位字母数字）。
  - Stop If Alone（独居时停发）、In Inventory（界面内是否发送）、死亡/死亡界面/前 10 tick 守卫，与参考一致。
  - 参考的 DynamicSettingList 与客户端命令管理器无等价值件，多消息改为固定 3 条，屏蔽以 `/` 开头的内容。

### 校验

- 双栈注册 631/631（PARITY_OK）；`SpammerAugustus.java` 两栈逐字节一致；Forge jar 含类。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5606 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

## 2026-12-05 — 新增移植 Line（Augustus，移动轨迹/旋转可视化）

### 新增模块

- `Line - Augustus`（`render/LineAugustus`，Category.RENDER）：移植自 Augustus `Line`。
  - MoveLine：每 tick 记录玩家位置，按 Line Time 淡出绘制轨迹线（可按传送清空）。
  - AuraLine：记录真实视角朝向点（帧采样 + 每 tick 采样），画朝向连线；每 tick 采样点画成 0.002 半边长的实心小方块，便于检查 KillAura 的转法；KillAura 有目标时暂停帧采样（与参考一致）。
  - 参考的 Blur/Shadow 后处理无对应基建，改为逐顶点 alpha 淡化近似；朝向向量换算（cos/sin 组合）与参考公式一致。
  - 传送清列表在 Netty 线程包回调里，用 `MainThreadUtil.run` 回主线程执行。

### 校验

- 双栈注册 630/630（PARITY_OK）；`LineAugustus.java` 两栈逐字节一致；Forge jar 含主类与 `Sample` 内部类。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5605 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

### 风险 / 未实机验证

- 未实机：轨迹线与既有的 BreadCrumbs/Tracers 视觉重叠，可择一使用；AuraLine 的方块点数量随 Line Time 增长，默认 3 秒约 60 个点。

## 2026-12-05 — 新增移植 Model（Augustus，HUD 模型预览）

### 新增模块

- `Model - Augustus`（`render/ModelAugustus`，Category.RENDER）：移植自 Augustus `Model`。
  - HUD 上渲染自己的玩家模型，支持 X/Y 百分比定位、缩放、YawRot（转身时按自转角差 ±8° 左右摆动）。
  - 复用 `RenderManager.renderEntityWithPosYaw`；渲染前后保存/还原玩家 renderYawOffset/yaw/pitch/yawHead 与 GL 灯光/纹理状态。
  - 混淆环境无 `rotationPitchHead` / `setRenderNameTag`，改用 `rotationPitch` 与 `setAlwaysRenderNameTag(prev)` 等价替代；渲染主体放 try/finally，异常也会还原朝向与阴影/名字牌开关。

### 校验

- 双栈注册 629/629（PARITY_OK）；`ModelAugustus.java` 两栈逐字节一致；Forge jar 含该类。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5603 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

### 风险 / 未实机验证

- 未实机：模型在 GUI 空间（Render2D）渲染，缩放到 100 时可能超出屏幕，按百分比坐标可调；未见与既有 TargetHUD 模型渲染冲突。

## 2026-12-05 — 深度检查轮（渲染热路径分配优化）

### 优化

- `SkyWars - RavenB4`：原先每帧新建 ArrayList、排序、StringBuilder + String.format；改为每 tick 重建最多 N 条缓存文本，Render2D 只画缓存，帧线程零分配。
- `TntESP - Augustus`：伤害文本改为每 tick 格式化一次缓存，Render2D 直接复用（原先每帧 String.format）。
- `HungerDisplay - Augustus`：饥饿/血量/吸收数值不变时复用上次文本，避免每帧 String.format。
- `CompassHUD` 已是变化检测缓存，未改；`TargetHUDBased` 的血量插值文本每帧变化，保持现状。

### 校验

- 三文件两栈逐字节一致；双栈注册 628/628（PARITY_OK）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5602 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

## 2026-12-05 — 深度检查轮（收包线程共享集合并发修复）

### 修复

- Netty 线程写、主线程读的普通集合改为并发集合，避免 ConcurrentModificationException / 可见性问题：
  - `HypixelStaffDetector.staffNames`：HashSet -> `ConcurrentHashMap.newKeySet()`（收包线程 addAll，渲染线程 contains/forEach）。
  - `WatchdogDolphin118Jesus.packets`、`WatchdogWater118LongJump.heldPackets`、`WatchdogFlight.packets`、`WatchdogFireBallLongJump.heldPackets`、`WatchdogLongJump.heldPackets`：ArrayList -> `CopyOnWriteArrayList`（收包线程 add/cancel，主线程 replay/clear）。
- 这些模块的“扣包-回放”语义不变，只换容器类型；字段类型同步改为 `List<Packet<?>>`。

### 审计范围

- 扫描全部 `PacketReceiveEvent` 监听体内对集合字段的 add/put/remove/clear：除上述已修复项外，其余写集合的监听器本身已使用并发容器或在主线程执行（`ChatUtil` 统一转主线程）。
- 只读跨线程访问（坐标、速度）保持不动；发包类监听沿用现有 PacketUtil 语义。

### 校验

- 双栈注册 628/628（PARITY_OK）；补丁文件两栈同步。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5602 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

## 2026-12-05 — 新增移植 KillMessage（Augustus）

### 新增模块

- `KillMessage - Augustus`（`player/KillMessageAugustus`，Category.PLAYER）：移植自 Augustus `KillMessage`。
  - 收到聊天包且内容同时含自己名字与某个实体名时，按 `Sequence`（YourFirst/OpponentFirst/Irrelevant）判定顺序，登记 `名字 -> 发送时间`。
  - `Tick` 里到点后按 `Kill Message Mode`（Augustus/L/GG/GG AC/Hahaha/Spectate/Random/Custom）发公屏，Random 循环四种文案；`In Inventory` 控制开界面时是否发。
  - 收包在 Netty 线程：先取文本，再 `MainThreadUtil.run` 到主线程遍历实体并改待发表；待发表用 ConcurrentHashMap，`WorldChange` 清空。
  - 参考的 DynamicSettingList 多行自定义文案无等价值组件，Custom 模式收敛为单条 `Custom Message`（已在注释记录）。

### 校验

- 双栈注册 628/628（PARITY_OK）；`KillMessageAugustus.java` 两栈逐字节一致；Forge jar 含类且 ModuleManager 引用正确。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5602 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

### 风险 / 未实机验证

- 未实机：依赖服务端死亡消息文本格式（名字必须出现在同一聊天行）；名单取自当前世界已加载实体。

## 2026-12-05 — 深度检查轮（onDisable / MoveUtil 空指针批量修复）

### 修复

- `EffectFullBright`：TickEvent 在主菜单同样派发，onTick 直接 `aEg.thePlayer.addPotionEffect` 会每 tick 刷 NPE；已加玩家判空，onDisable 的 removePotionEffect 同步加判空。
- onDisable 玩家状态恢复批量加保护（切世界/主菜单关模块时 thePlayer 可能已空，原实现会抛错并跳过收尾）：
  - Step 家族（NewNCP/Matrix/NCPPacketless/Vulcan/Vanilla/NCP/Watchdog）stepHeight 复位；
  - Fences/HurtCamera/NoClip/FreeCam/FreeLook 状态还原；
  - SilentSneak / Sprint / WatchdogPredictionFullBlockPhase / Watchdog6TickSpeed / WatchdogPredictionSpeed / SlimeNCPFlight / VerusSpeed / WatchdogSpeed / WatchdogFlight / MiniBloxFlight / WatchdogFireBall(2)LongJump / WatchdogLongJump / NCPSneak / VulcanSprint / WatchdogSprint / WatchdogTower / WatchdogJumpSprint / MatrixDamageFlight / Watchdog2Flight / WatchdogPredictionFlight / GrimPhase。
  - 各模块自身的 flag 复位（如 speedDisabled、heldPackets、appliedTimer、tU）保持无条件执行，避免判空后丢失收尾。
- `MoveUtil` 中央兜底：`stop()`、`strafe()`、`strafe(double)`、`isMoving()` 在 thePlayer 为空时直接返回，覆盖 20+ 个 Flight/LongJump/Speed 在 onDisable 里调用 MoveUtil 的场景。

### 校验

- 双栈注册 627/627（PARITY_OK）；补丁文件仅存在历史 Java 8 降级写法差异，语义一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5601 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

### 未处理（记录）

- 其余 onDisable 中已带判空或仅复位无关玩家状态的模块未改动；`Scaffold` 等复杂收尾保持原逻辑。

## 2026-12-05 — 深度检查轮（新增模块审计 + 全局值审计）

### 修复

- `TntESP - Augustus`：未开启 `Death Circle` 时仍每 tick 反解致死半径（每次约 80 轮减伤计算）。改为仅在开启时计算，关闭时直接置 0，省掉每 tick 的无谓开销。

### 审计结果

- 新增三模块（TntESP/FastUse/SpeedMine）取值全部有引用；未发现区间反向、默认值越界。
- 全局扫描（全部 `module/impl`）：`ModeValue` 默认值不在子模式 = 0；`NumberValue` min>max 或默认越界 = 0；`aliases` 重复 = 0。
- `private final *Value` 未被 `this.x` 引用的 72 条均为误报：一类是 `ModeValue` 绑定子模块（如 NoRotate 的 Cancel/Edit），一类是 `BooleanValue` 第 4 参绑定子 disabler（如 Disabler 的 Cubecraft/WatchdogPrediction），均由值系统接管注册，非 dead-setting。

### 校验

- 双栈注册 627/627（PARITY_OK）；`TntESPAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5601 VERIFY_ERR=0，LINK_ERR=35（外部平台 API）。

## 2026-12-05 — 新增移植 TntESP（Augustus 变体）

### 新增模块

- `TntESP - Augustus`（`render/TntESPAugustus`，Category.RENDER）：移植自 Augustus `TntESP`。
  - 每 tick 用 Frustum 收集视野内已点燃 TNT（bbox 外扩 9），画 8 格爆炸球（GLU 线框+填充双层），可选致死半径球（按玩家当前血量反解）。
  - 屏幕显示估算爆炸总伤害（X/Y 百分比定位）。
  - 伤害公式对齐原版：格挡 -> 护甲（25 满点）-> 抗性 -> 保护附魔（EnchantmentHelper 汇总，含爆炸保护）-> 吸收；考虑距离衰减与 `World.getBlockDensity` 方块密度。
  - `DamageSource` 构造器为 protected，用内部 `ExplosionSource` 子类构造等价 explosion 伤害源；GLU Sphere 复用为字段，避免每帧新建。
- 与既有 `TNTDangerZone - FDPClient` 的区别：本变体额外计算伤害与致死半径，后者只画固定半径圈；来源、语义不同按变体并存。

### 校验

- 双栈注册 627/627（PARITY_OK）；`TntESPAugustus.java` 两栈逐字节一致；Forge jar 含主类与 `ExplosionSource` 内部类，ModuleManager 常量池含类名。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5601 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 错误）。

### 风险 / 未实机验证

- 未实机：致死半径按“无遮挡最坏情况”反解（与参考一致），实际有掩体时偏保守；`fontRendererObj.FONT_HEIGHT` 在该混淆环境不存在，垂直居中改用固定 9px（原版字体高度）。

## 2026-12-05 — 新增移植 FastUse（Augustus 变体）

### 新增模块

- `FastUse - Augustus`（`player/FastUseAugustus`，Category.PLAYER）：移植自 Augustus `FastUse`。
  - `Packet` 模式：使用中累计到 `32 - Packets*PacketLoops` 后每 tick 补发 `Packets` 个空 tick 包，累计 32 时 `onStoppedUsingItem` 提前结束。
  - `NewPacket` 模式：先把 `itemInUseCount` 减去 `Packets`，再补同样数量的包。
  - PacketMode `Default` 发 `C03PacketPlayer(true)`（走 sendNoEvent，避开发包事件）；`Legit` 调 `onUpdateWalkingPlayer()`。
  - 物品过滤：Food / Other（药水+牛奶）/ Bow 三个布尔近似参考的 MultiOption；Only While Moving / Only At Full Life / Only On Ground 对齐。
- 与既有 Rise `FastUse`（固定 C06 连发简版）来源不同，按“按来源保留变体”并存。
- 参考的 `TimeManipulation`（Timer 额外 tick，本项目无逐 tick 额外量原语）与 `Grim-1.17`（rotationController 微调+重发包）未复刻，已在类注释记录。

### 候选判定（Raven/Augustus 顶层未覆盖清单）

- Raven `Weather`：`Ambience` 已覆盖时间/天气/雨强度（含 S03/S2B 拦截），不重复；其雷击需要 WorldServer/反射 World 内部字段，不移植。
- Raven `VPN Status`/`CameraModules`/`ShadersModule`/`ExtendCamera`/`ScaffoldBob`/`DuelsStats`/`SumoFences`/`Telly`/`Jappylay`/`SpeedBuilders`/`Hud*`/`AntiCheat`：空壳/钩子/外部服务/重基础设施，跳过。
- Raven `Jump45`：依赖其 rotationController 的 getRotations 回调 + 鼠标重射线，本项目的 RotationComponent 无法等价接管点击时的视角，跳过。
- Augustus `SnapTap`/`PortalScreens`/`SwingAnimation`/`BrightPlayers`/`CameraNoClip`/`Barriers`/`NoBlockParticles`/`AntiCactus`/`CenteredPotionInventory`/`NoArmorOverlay`/`BlockAnimation`/`NoPotionParticles`：参考里为空壳或纯 mixin 属性壳，按“不塞占位模块”跳过。
- Augustus `NoDiscordRPC`/`ProtocolVersion`/`AquaMessenger`/`ModelRenderer`/`CustomCamera`/`AspectRatio`/`CustomGlint`/`CustomItemPos`/`M2DItems`/`SmartRaytrace`/`NoPotionParticles` 等：依赖特定外部组件/渲染钩子，跳过（沿用既有归档）。
- 其余同名模块（FullBright/PotionHUD/ItemESP/BlockOverlay/Chat/KeyStrokes 等）：已有等价实现。

### 校验

- 双栈注册 626/626（PARITY_OK）；`FastUseAugustus.java` 两栈逐字节一致；Forge jar 含 `FastUseAugustus.class` 且 ModuleManager 常量池含类名。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5598 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 错误）。

### 风险 / 未实机验证

- 未实机：Default 模式多发包可能被反作弊统计；Legit 模式在 PreUpdate 里提前调用 `onUpdateWalkingPlayer()`，会额外派发一次 PreMotion/PostMotion，默认模式不走这条路。

## 2026-12-05 — 新增移植 SpeedMine（Myau 变体）+ 候选判定

### 新增模块

- `SpeedMine - Myau`（`combat/SpeedMineMyau`，Category.COMBAT）：移植自 Myau `SpeedMine`。每 tick 把 `blockHitDelay` 压到 `Delay+1`，并在 `isHittingBlock` 时给 `curBlockDamageMP` 一个每 tick 下限 `0.3 * Speed%`（不是秒破）；创造模式跳过。只动 `PlayerControllerMP` 公开字段，无需 mixin accessor。
- 与既有 `FastMine - RavenB4`（改 blockHitDelay + BreakSpeed 视觉推进）来源、语义不同，按“按来源保留变体”并存。

### 候选判定（Myau 22 个未覆盖同名模块）

- `Notifications`：Nova 已有 `Notification - RavenB4`（ModuleToggleEvent + NotificationComponent），等价覆盖，不重复移植。
- `ViewClip`：效果来自 `MixinVisGraph` / `MixinEntityRenderer`（视锥与相机裁剪），Nova 无法新增挂钩，按空壳不移植。
- `AntiObbyTrap`：效果来自 `MixinWorld` 对 `rayTraceBlocks` 的 Redirect（把眼位所在实心方块视作空气/置空），需方块射线钩子，Nova 无对应事件，不移植。
- `FullBright` / `PotionEffects` / `ItemESP` / `BedPlates` / `Blink` / `Jesus` / `LongJump` / `Chams` / `Animations` / `Spammer` / `FlagDetector` / `AntiAFK` / `NoJumpDelay` / `Reach` / `Sprint` / `KeepSprint` / `InvWalk` / `AntiVoid` / `ClientSpoofer`：同类已有实现，不重复。
- `AntiDebuff`（Myau）：属性壳，效果在其 mixin 里，跳过。

### 校验

- 双栈注册 625/625（PARITY_OK）；`SpeedMineMyau.java` 两栈逐字节一致；Forge jar 含 `SpeedMineMyau.class` 且 ModuleManager 常量池含该类名。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（86,451,585 B）。
- 全 jar ok=5597 VERIFY_ERR=0，LINK_ERR=35（launchwrapper/Nashorn/Bukkit/Bungee/ProtocolSupport 外部 API，无 `com.alan` 错误）。

### 风险 / 未实机验证

- 未实机：Speed 默认 15%（每 tick 下限 0.045，与原版挖掘节奏接近）；调高到 100% 时每 tick 0.3，反作弊可检测，仅供测试。

## 2026-12-04 — 新增移植 Spider（Augustus 变体）+ 候选判定

### 新增模块

- `Spider - Augustus`（`movement/SpiderAugustus`，Category.MOVEMENT）：移植自 Augustus `Spider`。贴墙（水平被挡住）时按 `Timer`（0.1..2.0，默认 1.0）加速全局 tick 速度，更快“蹭”上墙；离开墙面立即恢复 1.0。与既有 `Spider - NightX`（按模式给 motionY 徒手爬墙）**来源不同**，按“按来源保留变体”并存。参考还含 BoundingBox 爬墙（依赖其方块碰撞箱改写，Nova 无对应原语）→ 未复刻。
- 持久全局复位：`timer.dzD` 离开墙面与关闭模块时均复位为 1.0。

### 候选判定（本轮评估的其它 Augustus 同名模块）

- `Parkour`（Augustus）：核心“边缘自动跳”已被 Nova `AutoParkour`(NightX) 覆盖；独有的 Diagonal(45°) 依赖私有 `rotationController.requestYaw` → 不移植。
- `AirStuck`：依赖 `MoveEntity`/`GameLoop`/`Key` 事件（Nova 无这些事件类型）→ 不移植。
- `Spider`（Augustus）：仅差 `Timer`（撞墙加速 tick）→ 可落地，已移植（见上）。

### 校验

- 双栈注册 624/624，PARITY_OK；`SpiderAugustus.java` 两栈逐字节一致；jar 含 `SpiderAugustus.class`。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5596 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认 `Timer=1.0`（等于原速）；调高后贴墙时全局加速游戏 tick（与参考一致，反作弊可检测，仅供测试）。

## 2026-12-04 — 新增移植 FastLadder（Augustus 变体）

### 新增模块

- `FastLadder - Augustus`（`movement/FastLadderAugustus`，Category.MOVEMENT）：移植自 Augustus `FastLadder`。爬梯/爬藤时按 `Timer`（0.1..2.0，默认 1.0）加速全局 tick 速度；`Stop On End`（默认开）在离开梯子时给 0.2 向上动量以衔接跳跃；`Vines`（默认开）把藤蔓也算可攀爬方块。
- 与既有 `FastLadder`（NightX 变体，按自定义位移速度爬梯）**来源不同**，按“按来源保留变体”策略并存，不合并。

### 深度检查

- **持久全局状态复位**：`timer.dzD` 是持久全局状态，本模块在“离开梯子”与“关闭模块”两条路径都复位为 1.0（否则游戏会一直加速/减速）——与前几轮 Step/Flight/NoFall/Phase/Jesus 父模块复位治理一致。
- `Blocks.ladder` / `Blocks.vine` 在本 deobf 均存在，编译通过即证。

### 校验

- 双栈注册 623/623，PARITY_OK；`FastLadderAugustus.java` 两栈逐字节一致；jar 含 `FastLadderAugustus.class`。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5595 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认 `Timer=1.0`（等于原速）、`Stop On End`/`Vines` 默认开；调高 Timer 会全局加速游戏 tick（与参考一致，属反作弊可检测项，仅供测试）。

## 2026-12-04 — AutoRegister 补打印开关 + 临时旋转还原全覆盖复查

### 改进

- `AutoRegister - Augustus`：补参考 `PrintOnLogin`/`PrintOnRegister` 的可落地部分——新增 `Print On Login` / `Print On Register`（默认关）。命中注册/登录提示时在**本地聊天**打印“正在注册/登录（N ms 后发送）”。
- 安全取舍：参考实现把密码拼进提示文本（`" with " + password`），会造成密码在聊天记录里泄露；本实现**不回显密码**，只提示动作与延迟。

### 深度检查

- 覆盖性复查：全仓“临时修改 `thePlayer.pl/rotationPitch` 后调用 MC 方法（sendUseItem/onPlayerRightClick/rayTrace/attackEntity/windowClick…）且无还原”的方法 —— **0 命中**（AutoMLG 修复后临时旋转类已全覆盖）。
- 清单项判定：`AutoGapple.SilentSlotSwitching` —— 该模块用 KeyBinding 模拟使用（非 sendUseItem），静默切槽需改交互方式、回归面大 → 跳过；参考 `Get password from txt if present` 依赖其资源文件/私有文件工具 → 跳过。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoRegisterAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：两项默认关；开启后仅本地聊天多一行提示（不发送到服务器）。

## 2026-12-04 — AutoMLG 视角残留修复 + 玩家状态早退扫描

### 修复（真实 bug）

- `AutoMLG.pickupWater`：为对准水面把玩家视角临时改为俯视角度后调用 `sendUseItem`，若该调用抛错则**视角不还原**（玩家视角停在俯视）。已用 try/finally 保证还原视角。

### 深度检查（玩家状态早退扫描，新增）

- 扫描“改 `thePlayer.pl/rotationPitch/onGround/cameraYaw/motion*` 之后，同方法内出现 `return` 但无还原”的模块，命中 3 处，逐个核实：
  - `AutoMLG.pickupWater`：**真缺陷**（sendUseItem 抛错不回视角）→ 已修。
  - `Watchdog2LongJump.onEnable`：赋值的是**原值**（`pl = lockedYaw`，lockedYaw 取自当前 yaw）→ 误报，不改。
  - `KillAura.snapshotRotations`：方法名即“快照”，只读取保存旋转、不改实角 → 误报，不改。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoMLG.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：仅在 sendUseItem 抛错的异常场景下改变（原来视角卡在俯视，现在还原）；正常拾水路径不变。

## 2026-12-04 — AutoDisable 补延迟恢复（Retoggle）+ 早退扫描

### 改进

- `AutoDisable - Augustus`：补参考 `RetoggleModulesAfterXMs` 的可落地部分——新增 `Retoggle After (ms)`（默认 0=不恢复，0..5000）。触发关闭时记录被关的模块，到期（Tick 驱动）自动重新启用原为开启的模块；`onDisable` 清空待恢复列表（用户手动关掉本模块后不再自动打开）。
- 参考的“强制静默锁定 N 毫秒”（`Forcedisable modules for x ms` + `toggleLocked`）依赖其模块锁定机制，Nova 无对应原语，**未复刻**（已在类注释写明）。

### 深度检查

- 新增扫描：“切槽赋值之后同方法内存在 `return` 但无还原”→ 唯一命中 `ScaffoldBase.placeBlock`，逐行核实为**误报**：该方法所有 `return false` 早退都发生在**切槽之前**，切槽后只有 `return true`，无残留。
- 切槽类模块的异常路径治理已闭环：`AutoPot`(try/finally)、`AutoEat`/`AutoUse`(catch+restore)、`AutoRodMoonLight`(早退即 restore)。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoDisableAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认 0=不恢复，行为与旧版一致；设置 >0 后被关闭的模块会在到期后自动重新启用（仅恢复本次触发时被关且当前仍为关闭的模块）。

## 2026-12-04 — AutoRodMoonLight 手持槽残留（真实 bug，正常路径）

### 修复（真实 bug）

- `AutoRodMoonLight`：切到鱼竿槽后，若回读手持不是鱼竿（`held == null || item != fishing_rod`）则直接 `return`，**没有切回原槽** —— 玩家手持被留在鱼竿槽。这在**正常路径**即可发生（切槽同步后手持未按预期更新），比异常路径更严重。已改为该早退分支调用 `restoreSlot()` 立即切回并结束使用状态。

### 深度检查

- 新增扫描：全仓“切槽后调用可能抛错的 MC 方法（`windowClick`/`onPlayerRightClick`/`sendUseItem`/`setItemInUse`/`clickBlock`/`attackEntity`）且无 try-finally”的模块 18 个，逐一核实：
  - `AutoRodMoonLight`：确认真实缺陷 → 已修。
  - `AutoSoup`/`AutoGapple`/`ProjectileAimBot`/`ThrowPots`/`AutoLava`/`GommeMode*`/`AutoProjectiles` 等：切槽-使用-还原在同一方法内顺序执行，末尾统一还原（或有 `resetCycle/restore` 兜底）→ 正常路径无残留。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoRodMoonLight.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：仅在“切槽后未取到鱼竿”这一分支改变（原来卡在鱼竿槽，现在切回）；正常甩竿路径不变。

## 2026-12-04 — AutoEat/AutoUse 异常路径还原手持槽（真实 bug）

### 修复（真实 bug，同类扩散）

- `AutoEat - Augustus`：`sendUseItem` 抛错时不会还原手持槽（切到食物槽后异常中断），玩家手上物品被留在食物槽。已用 try/catch 包裹：失败时调用 `restore()` 还原并继续抛出异常（保持既有错误可见性）。
- `AutoUse - Augustus`：同一模式（切到目标物品槽后使用）同样问题，已同样修复。
- 与上一轮 `AutoPot` 的 try/finally 修复构成同一类缺陷的完整治理（三个切槽类模块）。

### 深度检查

- 复核 `AutoSoup`/`AutoGapple`：其切槽-使用-还原路径在同方法内顺序执行且末尾统一还原（`AutoSoup` 另有 `resetCycle()`、`AutoGapple` 有 `restore()`），异常路径由各自的 onDisable/reset 兜底 → 本轮不重复改。
- 清单核实：`AutoGapple.JumpAndPressS` 已有；`CombatPearl` 已补静默切槽。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoEatAugustus.java`、`AutoUseAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：仅在使用接口抛错的异常场景下行为改变（原来卡在物品槽，现在还原）；正常路径完全不变。

## 2026-12-04 — AutoPot 异常路径槽位还原 + onDisable 复位 + 复用安全审计

### 修复（健壮性）

- `AutoPot - Augustus` 真实切槽投药路径原先直接顺序执行“切槽→sendUseItem→还原槽”，若 `sendUseItem` 抛错则**不会还原槽位**（玩家手上物品被留在药水槽）。已改为 `try/finally` 保证还原，并新增 `onDisable` 同步手持槽（关闭模块时确保与服务端一致）。

### 深度检查

- **复用/配置键安全审计**：全仓简单类名重名 0；`@ModuleInfo.aliases` **首个别名**（即 `ConfigFile` 使用的配置键）跨模块重复 0 —— 不存在配置互相覆盖。
- **onDisable 复位审计**（新增扫描：写 `timer.dzD`/`gameSettings.*`/`thePlayer.pl|rotationPitch|onGround|cameraYaw|motion*`/`currentItem` 但 onDisable 未提及）命中 30+ 个，逐类核实：
  - `AutoPot`：两条投药路径都即时还原槽位（静默路径发 C09 还原、真实路径改回 previous）→ 原判定为误报，但**发现真实异常路径缺口**，已用 try/finally 修正并补 onDisable。
  - 其余多为“每 tick 立即重算/瞬时字段”（hurtTime 置 0、motion 覆写、silent 旋转由 RotationComponent 接管），或一次性动作（`QuickTurn`/`SelfDamage`/`SpinRaven` 刻意不复位）→ 非残留。
- 清单核实：`AutoGapple.JumpAndPressS` 经核实 Nova **已实现**（清单按名匹配误报）。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoPotAugustus.java` 两栈逻辑一致（Forge 保留 Java8 的 instanceof+强转写法）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：仅在 sendUseItem 异常时行为改变（原来会卡在手持槽，现在会还原）；正常路径无变化。

## 2026-12-04 — CombatPearl 补静默切槽

### 改进

- `CombatPearl - Augustus`：补参考的 `Silent Slot Switching`（**默认关**，保持原真实切槽行为）。开启后只发 C09(`client.l`) 切槽包 + C08 放置包完成掷珠，**本地 `currentItem` 不变**（服务端槽位与本地一致，无可见切手）。参考用私有 `SilentSlotManager`，Nova 无对应基建，此处为等价近似实现。

### 深度检查

- 清单核实：`CombatPearl` 的 `MinHealth`/`MinDistance` 经语义归一确认 Nova **已实现**（清单按名匹配误报）；仅 `SilentSlotSwitching` 为真缺口。
- C09 类名核实：本 deobf 无 `C09PacketHeldItemChange`，持物切换包类名为混淆后的 `net.minecraft.network.play.client.l`（与 AutoPot 静默切槽一致），C08 为 `C08PacketPlayerBlockPlacement`——首次编译报“找不到符号”即因此，改用正确类名后通过。

### 校验

- 双栈注册 622/622，PARITY_OK；`CombatPearlAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认关＝原行为；开启为静默掷珠，服务端收到切槽+放置包，本地手部显示不变。

## 2026-12-04 — AutoEat 补连杀/施工互斥

### 改进

- `AutoEat - Augustus`：补参考的 `Not While KillAura`（默认关）与 `Not While Scaffold`（默认开，对齐参考）。前者：连杀模块启用且已有目标时不吃东西；后者：施工（Scaffold 启用）时不吃，避免与放置方块抢操作。`shouldEat()` 改为分段判定。

### 深度检查

- 依赖的互斥对象均为已注册模块：`KillAura`(combat) 与 `Scaffold`(player)，经 `this.e(X.class)` 获取并判 `isEnabled()`，取不到（未注册/未初始化）时不阻塞进食——与参考 `moduleManager.killAura.target == null` 的宽松判定一致。
- `Use Gapple` 经核实 Nova 已实现（清单误报，非缺口）。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoEatAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：`Not While Scaffold` 默认开 → 施工期间自动进食会暂停（与参考默认一致）；`Not While KillAura` 默认关 → 行为不变。

## 2026-12-04 — BreakIndicator 补小数位数

### 改进

- `BreakIndicator - Augustus`：破坏进度百分比原为固定 `%.0f%%`（整数百分比），补参考的 `Decimal Places`（默认 0，0..4），可显示 `45.7%` 等更精确的破坏进度。

### 深度检查

- 格式化字符串用 `"%." + n + "f%%"` 动态拼接，写临时类实测 0..4 位输出（`46%` / `45.7%` / `45.67%` / `45.670%` / `45.6700%`），确认 `%%` 转义与小数位拼接均正确，无格式化异常。

### 校验

- 双栈注册 622/622，PARITY_OK；`BreakIndicatorAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认 0 位整数百分比（与旧版一致）；>0 时显示小数进度。

## 2026-12-04 — FovModifier 补 FOV 过渡动画 + 清单项再判定

### 改进

- `FovModifier - Augustus`：补参考的 `Animation Time (ms)`（默认 0=瞬切，0..1000）。大于 0 时 FOV 在 Default/Sprint/Speed 之间**线性过渡**（记录过渡起点与时刻，按 elapsed/duration 插值），不再瞬间跳变；对齐参考的 AnimationTime（参考用缓动曲线，此处线性，观感接近）。`onEnable` 复位过渡状态，`onDisable` 仍恢复原 FOV。

### 清单项再判定（新增）

- `BedPlates.Scale`：Nova 的 BedPlates 是 Rise 原版渲染（多处缩放计算），加 Scale 需改动多处渲染代码、回归面大 → 跳过；参考的 `ScanRadius`/`DisplayDistance` 已被 Nova 的 `Range`/`Show Distance`/`Distance Scale` 覆盖。
- `FovModifier.AnimationModes`（缓动类型枚举）：参考依赖其 `AnimationUtil.getEasingNames` 私有体系 → 跳过，仅补 `Animation Time`。
- `AutoPot.HealHearts`：单位差异（hearts↔血量），非功能缺口。

### 校验

- 双栈注册 622/622，PARITY_OK；`FovModifierAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认 0=瞬切，行为与旧版一致；设置 >0 后 FOV 平滑过渡（原版瞬切，观感更顺）。

## 2026-12-04 — BlockMarker 补渲染距离 + 清单项再判定

### 改进

- `BlockMarker - Augustus`：补参考的 `Render Distance`（默认 30 格，0..200，0=不限制）。超出距离的标记不绘制，减少远景 clutter。

### 清单项再判定（新增）

- `AutoPot.InInv`：核实 Nova 已有 `In Inventory` 且逻辑等价（`currentScreen != null && !(inInventory && currentScreen instanceof GuiInventory)` 早退）→ 误报；剩余 `HealHearts` 是 hearts↔血量单位差异，非功能缺口。
- `AntiBot.BlockHits`：参考里**只声明、从未使用**（死设置）→ 不移植；`Debug` 为调试输出，价值低 → 跳过。
- `BlockMarker.Scripts` / `Radius to fill`：依赖参考的脚本系统（动态脚本条目），Nova 无 → 跳过；仅补可直接实现的 `Render Distance`。
- `AutoExtinguish.RandomizeYaw`：Nova 版走“临时改 pitch=90 射线检测”，不涉及旋转请求，无对应语义点 → 跳过。

### 校验

- 双栈注册 622/622，PARITY_OK；`BlockMarkerAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认 30 格——远处标记不再显示（属参考默认行为），可设 0 恢复全显示。

## 2026-12-04 — KillEffects 补击杀音效 + 新增设置回归校验

### 改进

- `KillEffects - Augustus`：补参考的 `Dragon Death Sound`（默认开，`World.playBroadcastSound(1018, pos, 0)` 末影龙死亡广播音）与 `Fire Sound`（默认开，`World.playSound(x,y,z,"item.fireCharge.use",...)` 火焰弹音效），此前只有闪电特效。参考还含"闪电时叠加雷声/爆炸声"，Nova 用 `World.playSound` 简化实现，未引入 `PositionedSoundRecord`（本 deobf 无该类）。

### 深度检查

- **新增设置回归校验**：逐个确认近几轮新增的 12 个设置均被真实读取（refs≥2 = 声明+使用），无死设置：`AntiAFK.onlyIfAfk/delayToStartAfterAfk`、`Coordinates.backGround`、`Tracers.maxRenderDistance`、`HeadHitter.notWhileScaffold`、`AutoLeave.leaveIfStaff/leaveIfAfk`、`RotationRecorder.onlyOnClick`、`AutoPot.cooldown`、`AutoDisable.disableOnWorldLoad`、`SelfDamage.repeat/repeatTicks`、`KillSay.inInventory`。
- 音效 API 核实（javap）：`World.playBroadcastSound(int,BlockPos,int)`、`World.playSound(double,double,double,String,float,float,boolean)` 均存在；`PositionedSoundRecord` 类不存在，故改用 `World.playSound`。

### 校验

- 双栈注册 622/622，PARITY_OK；`KillEffectsAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：两项音效默认开，击杀时会在本地播放（仅自己听到）；`playBroadcastSound` 也会向周围广播（与参考一致）。

## 2026-12-04 — 缺口清单语义化收敛 + HeadHitter 补 NotWhileScaffold

### 系统性收尾（清单降噪）

- 首版缺口清单按**设置名**匹配，误报较多（`AutoGapple.WhileRegeneration` 等其实已实现，只是命名不同）。改用**语义归一**（去标点/大小写、同义折叠：delay 系列、maxdist/maxdistance、remove/replace、fontsize/scale 等）重算，候选从 38 收敛到 **31**，误报大幅减少（`AutoGapple`/`AutoSoup`/`AutoPot`/`AntiAFK` 等已确认覆盖）。

### 改进

- `HeadHitter - Augustus`：补参考的 `Not While Scaffold`（默认关）。开启后施工（Scaffold 启用）时不触发撞头，避免与放方块冲突。

### 清单项判定（新增）

- `PerfectHit.ReduceCPSIfYouCanNotHitATarget`：参考逻辑只对 **EntityBlaze**（烈火人）降 CPS，本 deobf **无 EntityBlaze 类** → 不可忠实移植，跳过。
- `BugUp` 三项、`SilentMurder.TickDelay`：`AntiAFK` 语义归一后仅剩 `InInv`（已实现为 "In Inventory"，归一未折叠该项）→ 逐项核实为命名差异，非真缺口。
- `AntiStrike`/`BlockESP`/`Chat`：依赖计分板解析 / 渲染器重建 / Rise 原版聊天体系 → 已在上一轮判定不移植。

### 校验

- 双栈注册 622/622，PARITY_OK；`HeadHitterAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：`Not While Scaffold` 默认关，行为不变；开启后施工期间不再撞头。

## 2026-12-04 — Tracers 补最大渲染距离 + 清单项分类结论

### 改进

- `Tracers - Augustus`：补参考的 `Maximum Render Distance`（0..500，默认 0=不限制）。超过该距离（按眼睛到目标插值位置的距离平方比较）不画连线，避免远处实体拖出一堆长线。

### 清单项分类结论（缺口清单逐项判定，剩余项的处置）

- `BlockESP`：参考的 `Mode`(Old/New) 会触发 `onRenderModeChanged` 重建渲染器，Nova 无对应基建 → 不移植；`LineWidth` 需改 `RenderUtil.drawBoundingBox`（当前无线宽参数、影响所有调用方）→ 本轮不做，避免回归。
- `AntiStrike`：参考的 `Replace server name` / `Remove color codes` / `Use advanced filter` 作用于**计分板服务器名/IP 解析**（`updateScoreboardTitleServer` 给 HUD 提供数据源），不是聊天过滤开关；Nova 无计分板解析基建 → 不移植。
- `BugUp`：参考 `MaxDistance`(距上次地面距离) / `FallDistance` / `BugUpOnlyIfFallingIntoVoid`；Nova 已用 `Max Fall Distance` + `Only Void` 覆盖同等语义 → 无需补。
- `Chat`：Nova 的 Chat 是 Rise 原版实现（非 Augustus 移植），参考的 `FontShadow`/`NoChatLimit` 与其现有 IME/背景体系耦合深 → 不动。
- `SilentMurder`：缺口 `TickDelay` 实为已实现（Nova 命名 "Tick Delay"）→ 扫描误报。

### 校验

- 双栈注册 622/622，PARITY_OK；`TracersAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认 0=不限制，行为与旧版一致；设置 >0 后远处连线不再绘制。

## 2026-12-04 — 设置缺口清单化 + AntiAFK/Coordinates 补全

### 系统性收尾（缺口清单）

- 脚本化提取 Augustus 参考模块与 Nova 移植版的**设置项名集合**并做差集，得出「缺 1~4 项且可低成本补齐」的模块共 38 个，形成可执行的收尾清单（本轮补其中 2 个）。

### 改进（本轮补齐两项）

- `AntiAFK - Augustus`：补参考的 `Only If AFK`（默认关）+ `Delay To Start After AFK (ms)`（默认 10000，0..20000）。语义：达到 AFK 判定后还需再等指定毫秒才走动防踢，避免刚进服/短暂停顿就乱动。新增 `afkSince` 记录首次空闲时刻，活动恢复与 `onEnable` 时复位。
- `Coordinates - Augustus`：补参考的 `BackGround`（默认开）——在坐标文字后绘制半透明黑色底框（`RenderUtil.e`），提高可读性。

### 深度检查

- 清单核实：`SilentMurder` 的 `TickDelay` 实为已实现（Nova 命名 "Tick Delay"，扫描按名匹配误报）；`AntiSoup`/`AutoPot`/`AutoTool`/`AutoArmor` 等此前几轮已补齐。
- `Coordinates` 背景绘制使用 `RenderUtil.e(x,y,w,h,Color)` 与 `Font.getStringWidth/height`，均为仓库既有 API，编译通过即证。

### 校验

- 双栈注册 622/622，PARITY_OK；`AntiAFKAugustus.java`、`CoordinatesAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：AntiAFK 两项默认关（行为不变）；Coordinates 背景默认开，仅影响观感。

## 2026-12-04 — MurderMysteryRaven 补 MELEE 标签判定（真实保真缺口）

### 修复（真实保真缺口）

- `MurderMystery - RavenB4` 原判定只看物品**类型**（`ItemSword`=凶手、`ItemBow`=侦探），会把**路人手持普通剑**误报为凶手。Hypixel 凶器实际带 `ExtraAttributes.MELEE` 标签（参考实现的判定方式）。已补 `isMeleeWeapon()`：有 MELEE 标签即判定为凶器；无标签时退回按类型判断（服务器未发 NBT 的场景仍可用）。
- 与既有 `other/MurderMystery`（Rise 原版，名称含 "Knife" + MELEE 检测）并存，按"按来源保留变体"策略不做合并。

### 深度检查

- 核实 NBT API 在本 deobf 可用：`ItemStack.hasTagCompound()`、`NBTTagCompound.hasKey(String,int)`、`getCompoundTag(String)`、`hasKey("ExtraAttributes",10)`、`hasKey("MELEE",1)`——编译通过即证。
-  detective 判定仍用弓类型（Hypixel 侦探持弓且无 MELEE 标签），语义正确。

### 校验

- 双栈注册 622/622，PARITY_OK；`MurderMysteryRaven.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：MELEE 判定为"更严格"，持普通剑的玩家不再被误报；服务器未发 NBT 时行为与旧版一致。

## 2026-12-04 — AutoTool 工具/武器评分对齐参考（真实保真缺口）

### 修复（真实保真缺口）

- `AutoTool - Augustus` 原实现：
  - 挖掘只按 `getStrVsBlock` 选最快，且**只认 ItemTool**（忽略剑/剪刀），未计效率/耐久/精准采集/锐利附魔，也未计耐久损耗。
  - 攻击后切剑时取**第一把剑**（`instanceof ItemSword` 即返回），不做评分。
  参考 `AutoTool.scoreMiningTool/scoreWeapon` 是综合评分。已按参考逐项实现：
  - 挖掘评分：`getStrVsBlock` + 效率(仅矿速>1 时)/11 耐久 + 精准采集/11 + 锐利/33 − 耐久损耗/10000；候选含工具/剑/剪刀（铲与镐按物品 id 判定，1.8.9 无独立类）。
  - 武器评分：剑 `getDamageVsEntity` + 锐利×1.25 + 火焰附加/11 + 击退/11 + 耐久/11（+0.001）；斧等工具用 `damageVsEntity` 同权重。
- 效果：能自动换上带效率/耐久/精准采集的高效工具，攻击时换上伤害与附魔更优的剑。

### 深度检查（API 适配）

- 本 deobf 无 `ItemPickaxe`/`ItemSpade` 独立类（1.8.9 特性），`ItemShears` 存在；改用物品 id 判定镐(256/257/258、279/280/281)与铲(283)。
- `ItemSword` 无 `getAttackDamage()`，用 `getDamageVsEntity()`；`ItemTool.damageVsEntity` 是**字段**非 getter；`ItemStack.getItemDamage()` 存在——均经 javap 核实。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoToolAugustus.java` 两栈逻辑一致（Forge 保留 Java8 的 instanceof+强转写法）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）；jar 中已确认含 `scoreMiningTool/scoreWeapon/isPickaxe/isSpade`。

### 风险 / 未实机验证

- 未实机验证：选装备结果会与旧版不同（更看重附魔与耐久），属预期对齐参考。

## 2026-12-04 — AutoArmor 选甲评分对齐参考（真实保真缺口）

### 修复（真实保真缺口）

- `AutoArmor - Augustus` 的选甲评分原为 `damageReduceAmount + protection*1.5`，**只算基础减伤与保护附魔**，忽略了防爆/防弹/防火/耐久/荆棘/摔落等附魔，也未按参考那样对金甲头盔轻微降权。参考 `AutoArmor.scoreArmor` 的综合评分为：`(减伤 + (6 + 保护等级²)/3) * 2` + 防爆/50 + 防弹/50 + 防火/50 + 耐久/69 + 荆棘/50 + 摔落/50，金甲头盔 -0.01。已按参考逐项实现（Nova 用模式匹配，Forge 用 Java8 强转）。
- 效果：高等级综合防护/耐久附魔的盔甲能被正确优先装备，而不是只按保护等级挑。

### 深度检查

- 核实 deobf 具备全部所需常量：`Enchantment.protection/fireProtection/featherFalling/blastProtection/projectileProtection/thorns/unbreaking`、`ItemArmor.ArmorMaterial.GOLD`、`ItemArmor.getArmorMaterial()`、`armorType` 字段——全部存在，无替代实现。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoArmorAugustus.java` 两栈逻辑一致（仅 instanceof 写法差异）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：评分变化可能使装备选择与旧版不同（如带荆棘/防爆的护甲被优先），属预期对齐参考。

## 2026-12-04 — AutoPot 药水分类选择（真实保真 bug）

### 修复（真实 bug）

- `AutoPot - Augustus`：原选药逻辑把**不同类别的药效放在一起比 amplifier/duration**——加速药(amp1)、治疗药(amp0)混比时，加速药会因 amplifier 更高胜出，导致低血时不投治疗药。参考实现 `AutoPot` 是**按类别分组选**（HEALTH/REGEN/SPEED 各自选同类最优，`isBestPotionOfType`）。已改为：先由 `requiredCategory()` 按优先级（治疗 > 再生 > 速度 > 其它正面）确定本轮需要的类别，再仅在该类别内比较 amplifier/duration 选最强最久。
- 效果：低血时优先喝治疗药，且不会因"加速药更强"而错投。

### 深度检查

- 复核药水 ID 映射（Potion.heal=6 / regeneration=10 / moveSpeed=1）与 1.8.9 一致；喷溅判定 `ItemPotion.isSplash` 正确。
- `AutoPot` 仍取 `effects.get(0)` 作为该瓶主效果（与参考一致，参考同样只取首个效果）。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoPotAugustus.java` 两栈逻辑一致（Forge 保留 Java8 的 `instanceof`+强转写法，Nova 用模式匹配）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）；jar 中已确认含 `CATEGORY_*` 常量与 `requiredCategory()/effectCategory()`。

### 风险 / 未实机验证

- 未实机验证：默认 Heal/Regeneration/Speed 全开时行为更贴近参考；仅有"其它正面效果"药（allPositive）时仍走 CATEGORY_OTHER。

## 2026-12-04 — onEnable 写入/onDisable 复原配对审计

### 深度检查（配对审计）

- 扫描“`onEnable` 写入玩家/全局状态、`onDisable` 未复原”：初判 22 处 → 精化为**只看赋值**后仅 5 处，逐一核实：
  - `BlocksMCPhase`（motionY=0）、`Watchdog6TickSpeed`/`Watchdog2LongJump`/`WatchdogPredictiSprint`（把视角转到锁定 yaw）：均为**一次性动作赋值**，属设计语义而非需复原的残留。
  - `QuickTurn - Augustus`（本会话新增）：一次性转身，**刻意不复位**（复位会让转身被立刻撤销）。已在类内补注释说明该语义，避免后续审计反复误判。
- 复核上一轮 `AutoLeave` 的 AFK 基准字段：核实 `afkInit` 已复位，重新启用后首帧重置基准与活动时间，不会误判 AFK（误报）。

### 校验

- 双栈注册 622/622，PARITY_OK；`QuickTurnAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：仅补注释，无行为变更。

## 2026-12-04 — ViewBobbing 视角摇晃开关残留（真实 bug）

### 修复（真实 bug）

- `ViewBobbing`：在 PreMotion 中无条件把 `aEg.gameSettings.cfG = true`（= 关闭视角摇晃），但**无 onDisable 复位**——关闭模块后视角摇晃被永久禁用（需手动改设置或重进游戏才恢复）。已记录原值（`previousBobbing` + `bobbingChanged` 标记，首次写入时快照）并在 `onDisable` 复位为原值。

### 深度检查（gameSettings 持久项审计）

- 扫描全部 `gameSettings.*` / `entityRenderer.*` 写入点（24 处），逐条核实：
  - `Performance`（7 项）、`FullDebugInfo`、`ExtraBobbingRavenB4`、`GammaFullBright`：均有 old* 快照与复位，正确。
  - `Matrix2LongJump`：`hadViewBobbing` 记录 + onDisable 复位，正确。
  - `AbilitiesDisabler` / `Nuker`：只发包/用 `restoreFlying` 复位，误报。
  - `ViewBobbing`：确证未复位 → 已修。

### 校验

- 双栈注册 622/622，PARITY_OK；`ViewBobbing.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：复位只在关闭模块时执行；开启期间行为不变（摇晃仍被禁用，与原逻辑一致）。

## 2026-12-04 — 父模块 timer 残留修复（真实 bug，系统性）

### 修复（真实 bug）

- **系统性 timer 速度残留**：20 个 Mode 子模块（Step/Phase/Jesus/TerrainSpeed/NoFall/Disabler/Speed/LongJump/Flight 等族）会在启用期间把 `aEg.timer.dzD` 改成加速/减速值，而 `dzD` 是**持久全局状态**（TimerRange 系列显式复位即为佐证）。逐个子模块加复位不可靠（子模式切换/父模块关闭路径不同），故在**父模块**统一复位：`Step`、`NoFall`、`Phase`、`Jesus`、`TerrainSpeed`、`Disabler` 新增 `onDisable` → `aEg.timer.dzD = 1.0F`（`Speed`/`Flight`/`LongJump` 原本已有）。
- 效果：关闭这类模块后游戏速度立即恢复正常，不再残留加速/半速（此前需手动改设置或重进游戏）。

### 深度检查（持久全局状态审计）

- 审计“写全局状态但不在 onDisable 复位”：
  - `fovSetting` / `capabilities`：命中 `AbilitiesDisabler`、`Nuker` 两处，核实为**误报**——前者只发 C13 包不改本机状态，后者用 `restoreFlying` 复位。
  - `timer.dzD`：32 处初筛 → 抽查 `TimerRange*Slinky`（经 `reset()` 复位）、`MatrixSpeed`（父 `Speed` 已复位）、`TickBase`（确证未复位，上一轮已修）；本轮修掉父模块缺复位的一类。

### 校验

- 双栈注册 622/622，PARITY_OK；六个父模块两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：复位发生在模块关闭瞬间，对正在使用的加速模式无影响（仅关闭后生效）；不改变任何子模式逻辑。

## 2026-12-04 — TickBase 定时器半速残留（真实 bug）

### 修复（真实 bug）

- `TickBase`（已注册，默认模式 `Post`）仅在 `thePlayer.ticksExisted <= 20` 时设 `aEg.timer.dzD = 0.5F`，**之后无 else 复位、也无 `onDisable`**。`timerSpeed(dzD)` 会持久化（TimerRange 系列显式复位即为佐证），因此启用该模块第 20 tick 起游戏**永久半速**、切关也不恢复。已加 `timerSlowed` 标志：`>20` 时复位 `dzD=1.0`，并在 `onDisable` 兜底复位，避免残留半速。

### 深度检查（timer 复位审计）

- 扫描“写 `timer.dzD/timerSpeed` 但 `onDisable` 未内联复位”的模块 32 个，抽查 `TimerRange*Slinky` 等经 `reset()`/`resetState()` 在 onDisable 复位（误报）；`TickBase` 为确证未复位者，已修。其余同类多经 helper 复位或同 tick 恢复，`onDisable` 内联检查对“经 helper 复位”者存在误报，后续如需再逐个核。

### 校验

- 双栈注册 622/622，PARITY_OK；`TickBase.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认即 `Post` 模式；修复后前 20 tick 仍慢速，之后自动恢复正常速度，关闭亦恢复。

## 2026-12-04 — 回滚补全：解绑值消费者 + 配置应用时机验证

### 修复（完善上轮核心回滚）

- `Module.setEnabled` 失败回滚此前只解绑事件监听（`Client.a.e().c(this)`），但 `superEnable()` 在 `onEnable` 抛错前已注册 Mode/Boolean 值的消费者——回滚现补上对应 `ModeValue.wo().unregister()` 与 `BooleanValue.wu().unregister()`（与 `superDisable` 一致，但不调用 `onDisable` 以免其再因空 world 抛错）。彻底还原到“未启用”状态，无残留消费者。

### 深度检查（时机验证）

- 验证 `ConfigManager.tn()` 在 `LoginMenu`（启动、无世界）被调用并 `configFile.te()` 应用 `latest.json`——确认持久启用模块会在 `thePlayer==null` 时经 `setEnabled(true)`，正是核心回滚要防的路径，前提成立。
- `onDisable` 无判空解引用 32 处经分析均在 `setEnabled` 的 try/catch 内被兜住（无崩溃），记为低危噪声项。

### 校验

- 双栈注册 622/622，PARITY_OK；`Module.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：正常启用路径不经过异常分支，行为不变；仅启动期无世界启用失败的模块被完整回滚。

## 2026-12-04 — Module.setEnabled 失败回滚（真实 bug 根因）

### 修复（真实 bug）

- 根因：启动时配置恢复会对“持久启用”的模块 `setEnabled(true)`，此时 `thePlayer` 为 null。部分模块 `onEnable` 直接解引用玩家（如 `FreeCam` 的 `new Vector3d(thePlayer.posX...)`），抛错前字段未赋值（`position` 仍为 null），但模块**已被 `superEnable()` 注册到事件总线**；进游戏后其 `@EventLink` 渲染/移动监听每帧解引用未初始化字段 → 每帧 NPE（如 FreeCam 用 null position），且该模块“卡在启用但实际未初始化、需手动关开才能恢复”。
- 修复：`Module.setEnabled` 的异常分支回滚——置 `enabled=false` 并 `Client.a.e().c(this)` 解绑，彻底消除“已注册但未初始化”的监听器；用户进图后可正常重新开启。此前仅打印异常、保留 `enabled=true` 与注册状态，是错误的半初始化。

### 深度检查

- 定位链：`ConfigFile`（恢复 `state` → `module.setEnabled`）→ `Module.superEnable` 先 `b(this)` 注册再 `onEnable` → 异常仅被 catch 打印。全仓 33 处 `onEnable` 无判空解引用（历史记录）正是该路径的受害者；核心回滚一次性覆盖全部，无需逐个改 33 文件。
- 双栈打包一致（上轮）：1054/1054 模块类均在 Forge jar。

### 校验

- 双栈注册 622/622，PARITY_OK；`Module.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：正常游戏内启用（player 存在）不走异常分支，行为不变；仅“启动时无世界启用且 onEnable 依赖玩家”的模块改为安全回滚为禁用（不再卡死/每帧报错）。

## 2026-12-04 — Flight.onEnable 判空 + onEnable 解引用审计

### 修复（安全）

- `Flight.onEnable`：`aEg.thePlayer.ticksExisted` 无判空——若模块在无世界时被启用（配置持久化启动/从菜单开启）会抛 NPE（被 `setEnabled` 的 try/catch 兜住，不崩溃但刷错误且该次初始化失效）。加 `thePlayer != null` 判空。

### 深度检查（onEnable 解引用审计，记录）

- 全仓扫描 `onEnable` 直接解引用 `thePlayer/theWorld` 且无判空：**33 处**（多为 Flight/Speed/LongJump/Flight 变体）。核实 **均非 `autoEnabled=true`**，实际主要由用户在游戏内开启（此时 player 存在）；无世界时启用仅发生在“持久化启用 + 启动”边缘场景，异常已被 setEnabled 兜住。代表性地修好 `Flight`；其余 32 处记录为低风险延迟项，避免大规模改动引入回归。
- 重复同类型监听器（18 模块）多为带 `@EventLink(value=…)` 优先级的有意设计（Interface/Chat/Ambience 等），非 bug。

### 校验

- 双栈注册 622/622，PARITY_OK；`Flight.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：判空只在无玩家时跳过 `fakeDamage`，游戏内行为不变。

## 2026-12-04 — AutoDisable 补 World Load 触发 + 跨世界泄漏审计

### 改进

- `AutoDisable - Augustus`：补参考 `EventLoadWorld → disableConfiguredModules` 的等价能力——新增 `Disable on World Load`（默认关）。加载新世界（`WorldChangeEvent`，主线程派发）时按已勾选分类批量关闭模块，复用 `disableSelectedCategories()`。

### 深度检查（跨世界残留审计）

- 扫描“运行时 `.add()/.put()` 累积但无 `.clear()` 且无 `WorldChangeEvent`”的集合：命中 `StaffDetector.staffNames`、`PotionExtender.potions`（配置常量表，应持久，非泄漏）、`AutoBlockInMyau.blockScore`（方块名→偏好分常量表，非运行时数据）——**均误报，无真实跨世界残留**。
- 包类型强转审计：`(X) event.dq()/getPacket()` 无 `instanceof` 前置的**0 处**（无 CCE 风险）。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoDisableAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：World Load 触发默认关；开启后进图即按分类关闭，注意会关掉刚开局的战斗/移动模块。

## 2026-12-04 — AutoEnderPearl 虚空探测修正

### 修复（判定正确性）

- `AutoEnderPearl - Augustus` 的“是否落入虚空”向下射线原为 `min(0, posY-50)`：高空时只探到 y=0，若地面在 y=0 以下（如某些服务器 y<0 有地形/虚空）会误判。改为从脚部固定向下探 64 格，命中方块即非虚空，能正确覆盖 y<0 的地面与深虚空。

### 深度检查（误报排除）

- "PacketSend/PacketReceive → helper 未判空"扩展扫描命中 `NoFallRavenB4` 的 `active()/falling()`，但监听入口（第 38 行）已 `thePlayer==null||theWorld==null` 提前返回，属误报，不改。
- `AutoArmor` 的 Basic/OpenInv 两模式均有对应逻辑（OpenInv 有额外分支），非死选项。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoEnderPearlAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认 onlyIfFallingIntoVoid 且 fallDistance≥阈值才触发；64 格探测为启发式，极端深层地形下判定略有出入。

## 2026-12-04 — AntiFireBall 主菜单 NPE + 集合无界（真实 bug）

### 修复（真实 bug）

- `AntiFireBall`：其 `TickEvent` 处理器调用 `handleFireballs()`，后者直接读 `aEg.theWorld.loadedEntityList` / `aEg.thePlayer` **无判空**。`TickEvent` 主菜单也派发（ForgeHooks 实测），启用时每 tick NPE（此前 TickEvent 扫描只查 lambda 体内解引用，漏了经辅助方法的）。已在 `handleFireballs()` 入口加 `thePlayer==null || theWorld==null` 判空。
- `attackedFireballs` 仅增不清（UUID 不复用）→ 跨会话无界增长；加 `onDisable` 清空 + 超 2048 时清空上限保护。

### 深度检查（扩展审计）

- 新增扫描：`TickEvent` 处理器调用本类 helper、而 helper 解引用 `theWorld/thePlayer` 且无判空——**0 处**（AntiFireBall 为唯一，已修）。
- 复查 `DisplaceRavenB4`、`CriticalsSlinky`、`CriticalsPacketSlinky` 的扣包队列：均在 `onDisable`/`resetState` 调用 `flushQueue`/排空并发回，无失步。

### 校验

- 双栈注册 622/622，PARITY_OK；`AntiFireBall.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：判空仅在菜单/切服瞬间提前返回；集合上限不影响近距去重正确性。

## 2026-12-04 — KillSay 补 Delay/InInv（保真）

### 改进

- `KillSay - Augustus`：击杀提示由“立即发送”改为“入队 + Tick 发送”，补上参考 `KillMessage` 的 `Delay (ms)`（默认 0，即下一 tick 立即；可调 0..4000）与 `In Inventory`（默认关；关时背包打开期间不发送、关闭后补发）。`pending/sendAt` 用 `volatile`，`onEnable/onDisable` 清理队列。

### 深度检查

- `this.e(X.class).method()` 链式解引用与注册集核对：0 处引用未注册类（无潜在 NPE）。
- `Lag`/`Notifications` 覆盖确认：Nova 已有 `FakeLag`/`PlayerNotifier`/`NotificationRavenB4`/`DeathNotify`，无需重复移植。
- `KillMessage`（参考）与 Nova `KillSay` 等价（击杀发言），按其缺口补 Delay/InInv 即可，无需另建重复模块。

### 校验

- 双栈注册 622/622，PARITY_OK；`KillSayAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：Delay 默认 0，行为≈原样（多 ≤1 tick）；调大后延迟发送、更接近参考。

## 2026-12-04 — AutoLeave 补 Staff 离开 + 死模式分支审计

### 改进

- `AutoLeave - Augustus`：补参考的 `Leave If Staff Arrives`（默认关）。借现有 `StaffDetector` 名单：在场任一他人被判定为 staff 即断开，复用既有断开路径。`staffNearby()` 仅在开关开启时扫描，检测器未启用则直接 false。

### 深度检查（死模式分支审计，负结果）

- 扫描 `getName().equals("X")` 与 SubMode 列表的一致性。脚本初判大量命中，逐条核实后均为**误报**：部分 `"Name"` 是通过 **Mode 子类**（如 `new GrimReduceVelocity("Grim Reduce")`）注册、而非 `new SubMode`；部分属基类/其它 ModeValue 的选项（如 `On`、`Watchdog Jump`）。**未发现真正失效的模式分支**。
- 顺带核对 `ThrowPots` 12 个药水 ID 映射与 1.8.9 Potion ID 表一致（speed1/slowness2/strength5/heal6/damage7/jump8/regen10/fireRes12/waterBreath13/invis14/nightVision16/weakness18/poison19），无错位。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoLeaveAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：Staff 离开默认关；需先在 StaffDetector 配置名单，开启后在场检测到名单内玩家即断开。

## 2026-12-04 — SelfDamage 补 Repeat + Render2D 派发门槛核实

### 改进

- `SelfDamage - Augustus`：补参考的 `Repeat`（默认关）+ `Repeat Ticks`（默认 20，1..100）。开启后按间隔重新武装，周期性再次制造自伤（原为一次性）。`onEnable` 复位 `tickCounter`。

### 深度检查（Render2D 负结果，避免无谓改动）

- 反编译 `EntityRenderer.func_181560_a`(updateCameraAndRender)：`Render2DEvent` 派发（offset 753）位于 `Minecraft.field_71441_e != null`（theWorld，offset 506 `ifnull`）分支**之内**——Render2D **仅在存在世界时派发**。故 `Clipper`/`ExhibitionTargetInfo` 在 Render2D 内解引用 `thePlayer` **是安全的**，无需加判空（避免“不可能场景”的冗余校验）。
- `ThemeManager` 仅支持固定 `Themes` 枚举、无任意色设置，`CustomClientColor`（任意主题色）不可干净移植，跳过。

### 校验

- 双栈注册 622/622，PARITY_OK；`SelfDamageAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：Repeat 默认关；开启后每 `Repeat Ticks` 重新触发一次自伤（训练/测试用，注意会持续掉血）。

## 2026-12-04 — BlockTracker TickEvent 判空（真实 bug 续）

### 修复（真实 bug）

- `BlockTracker`（exploit）的 `TickEvent` 处理器直接迭代 `aEg.theWorld.playerEntities` 且无判空；`TickEvent` 主菜单也派发（见上轮 ForgeHooks 实测），启用状态下会每 tick 抛 NPE。已在入口加 `thePlayer==null || theWorld==null` 判空，双栈同步。

### 深度检查

- 全仓 `PacketReceiveEvent` 处理器解引用 `thePlayer/theWorld` 缺判空：**0**（此前线程修复已覆盖）。
- 全仓 `TickEvent`/`RenderGuiEvent`/`Render2DEvent` 缺判空扫描：`BedPlates` 已有 `isInWorld()` 守卫；`Clipper`/`ExhibitionTargetInfo` 为 Render2D（主要游戏内渲染），非 Tick 常驻入口，留待下一轮核实派发上下文再定。

### 校验

- 双栈注册 622/622，PARITY_OK；`BlockTracker.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：判空仅在菜单/切服瞬间提前返回，游戏内行为不变。

## 2026-12-04 — TickEvent 主菜单 NPE 防护（真实 bug）

### 修复（真实 bug）

- 反编译 `ForgeHooks` 确认 `TickEvent` 每客户端 tick 派发，**派发前只判 `Client.a != null`、不判 world/player**——主菜单下 `thePlayer` 为 null。全仓扫描出 4 个 `TickEvent` 处理器在无判空时解引用 `thePlayer.*`：`TickBase`、`GrimVelocity`、`NormalAutoClicker`、`VulcanSpeed`。这些模块若在菜单被启用（配置持久化/autoEnabled）会每 tick 抛 NPE（EventBus 逐监听 try/catch，隔离不崩溃但会刷错误日志、该 tick 逻辑失效）。已在四者 `TickEvent` 入口加 `thePlayer==null || theWorld==null` 判空。

### 深度检查

- 确认 `EventBus.d()` 对每个监听器 `try/catch(Throwable)` 并 `reportListenerError`，故此类缺陷表现为“每 tick 刷日志/逻辑空转”而非崩溃——仍属真实缺陷，已修。
- `PreUpdateEvent` 在 `EntityPlayerSP.onUpdate` 内派发（必在世界内），无需额外判空；`TickEvent` 才是需防的入口。

### 校验

- 双栈注册 622/622，PARITY_OK；四个文件两栈均加入相同判空（各自原有 Java21/Java8 语法差异保留）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：判空只在 player/world 为 null（主菜单/切服瞬间）时提前返回，正常游戏逻辑不变。

## 2026-12-04 — Hotkeys 每槽独立限流（行为修正）

### 修复（行为与文档不符）

- `Hotkeys - Augustus`：注释称“同一键 500ms 内只触发一次”，但实现用**单一** `lastKey/lastAt` 共享对，多键交替（key1→key2→key1）会绕过限流、同一宏被连发。改为**每 3 个宏槽各自独立**的 `lastKeys[]/lastAts[]` 限流，`matchSlot()` 先定位槽位再按槽判定，符合文档语义。

### 深度检查

- 复查 `MurderMystery - RavenB4`、`Hotkeys` 实现：命名/去重/换世界清空/玩家过滤均正确，未发现其它 bug。
- 确认 `aEg.theWorld.playerEntities` 为 `List<EntityPlayer>`（增强 for 无需强转）。

### 校验

- 双栈注册 622/622，PARITY_OK；`HotkeysAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认全未绑定（键码 0），行为不变；绑定后每个宏各自 500ms 节流。

## 2026-12-04 — AutoLeave 补 AFK 自动离开

### 改进

- `AutoLeave - Augustus`：补参考的 AFK 离开（`Leave If AFK`，默认关；`AFK Seconds` 默认 300，10..3600）。超过设定秒数无输入/位移/转向即自动断开，复用原 `sendQuittingDisconnectingPacket` 触发路径。
- 活动判定：前进/后退/左/右/跳/潜行/攻击(`cgK`)/使用(`cgI`) 任一按下，或位置变化 >1e-2、转向变化 >0.1°，刷新活动时间；首帧只初始化基准（`afkInit`），避免把“刚开启”误算为活动。`onEnable` 复位 `afkInit`/`triggered`。
- 同步更新类注释（AFK 已实现；StaffDetector/按键离开仍未复刻）。

### 深度检查

- `NumberValue` vs `BoundsNumberValue` 访问器：`AFK Seconds` 用 `wo()`（单值），修正误用 `wv()` 的编译错误；再次印证“仅 Bounds 有 wv()/wA()”。
- `AutoLeave` 其余条件（低血/岩浆/水/死亡）逻辑未变，触发统一走 triggered 防重发。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoLeaveAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：AFK 默认关；开启后站立不动超过阈值即断开（挂机防掉分/防误封）。GT/浏览器等外部活动不被计入，属预期。

## 2026-12-04 — RotationRecorder 补 Only On Click + sendUseItem 槽位同步核实

### 改进

- `RotationRecorder - Augustus`：补参考的 `Only On Click`（默认关）。开启时仅按住攻击键（`gameSettings.cgK.isDown()`）才记录视角帧，贴合参考的 `onlyonclick`（采集攻击时段的转向数据）。

### 深度检查（负结果 + 排除误报）

- **`sendUseItem` 槽位同步核实**：反编译 `PlayerControllerMP.sendUseItem` 确认其在发 C08 前**内部已调用 `syncCurrentPlayItem()`（C09）**。故本会话及既有模块中“先切 `inventory.currentItem` 再 `sendUseItem` 却没显式 sync”的写法（MidPearl/CombatPearl/AutoEat/AutoUse/AutoLava/ThrowableAura/AutoEnderPearl 等）**不会失步**，无需改动——记录此结论避免后续重复排查/误改。
- **键位混淆核对**：`gameSettings.cgK` = 攻击(左键)、`cgI` = 使用(右键)；`keyBindAttack` 在 deobf 中无对应名，改用 `cgK`。
- **设置保真对比**：脚本对 493 个 Rise 类与 Augustus 参考逐模块比对设置名。缺口较大的多为 Nova 有意简化/重实现的复杂模块（KillAura/NoSlow 自有设计），或 Rise 原版同名模块（AutoReconnect/AutoArmor 等，来源不同），或已文档记录的“未移植”子系统（AutoSoup 合成/补货、AutoPlay 菜单点击等），非本轮可低成本补齐项。

### 校验

- 双栈注册 622/622，PARITY_OK；`RotationRecorderAugustus`、`AutoEnderPearlAugustus` 两栈逐字节一致（后者仅补一行“sendUseItem 已内部 sync”的注释，逻辑回退到原样，更正此前误判）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：`Only On Click` 默认关，行为不变；开启后仅在攻击时累积帧。

## 2026-12-04 — AutoPot 随机冷却 + 过时注释修正

### 改进

- `AutoPot - Augustus`：把两次投掷间的固定 1000ms 冷却改为可配 `Cooldown (ms)`（`BoundsNumberValue`，默认 800..1200，区间随机），对齐参考实现的“随机点击延迟”，避免固定节奏被识别。

### 修正（注释与实现不符）

- `FastStop - Augustus`：原注释称“Legit 模式未复刻、故不列出”，但代码已列出并实现 Legit（`predict()` 简化运动学）。注释改为如实描述 Legit 的实现方式。
- `NoFall - Augustus`：原注释称“Blink 未复刻”，但代码已实现 `Blink Outgoing`（扣包 100ms 重发）。注释改为如实说明 Blink 已实现，仅 Collision/Legit 未复刻。

### 深度检查（参考保真）

- `FastStop` 与参考的设置/模式集对齐（None/Legit/Unlegit/Unlegit Edge × OnGround/InAir + NotWhileFlying），一致。
- `S27PacketExplosion.getX/Y/Z` 返回爆炸中心、`ExplosionModifier` 距离判定正确；`drawLine` 自减相机、调用方传世界坐标正确。

### 校验

- 双栈注册 622/622，PARITY_OK；`FastStop`/`NoFall` 两栈逐字节一致；`AutoPot` 两栈逻辑一致（Forge 保留 Java 8 的 `instanceof` 写法，Nova 用模式匹配）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认冷却 800~1200ms 略快于原固定 1000ms，投药更积极；可调范围 0..5000ms。

## 2026-12-04 — AutoTool 双延迟修复（真实 bug + 保真补全）

### 修复（真实 bug）

- `AutoTool - Augustus` 原切换条件 `if (previousSlot == -1 && now - lastAttack >= delay || now - lastSwitch >= delay)` 受 Java 运算符优先级影响实为 `(A && B) || C`：首次切换时 `lastSwitch==0` 使 `C` 恒真，导致 `Delay Before Switch` 在首次切换上形同虚设（总是立即切）。已改为按“首次/后续”分别取延迟并统一用 `now - lastSwitch >= delay` 门控，消除优先级陷阱。

### 保真补全

- 补上参考实现的 `Delay At Item Switch (ticks)`（`0..5`）：首次切入用 `Delay Before Switch`，之后连续换工具用 `Delay At Item Switch`，对齐 Augustus 的双延迟语义。`Silent`（静默槽切换）仍需静默槽基建，Nova 无，未列（已在类注释说明）。

### 校验

- 双栈注册 622/622，PARITY_OK；`AutoToolAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：默认延迟均为 0，行为与旧版一致（首次仍立即切）；用户把延迟调 > 0 时才开始真正生效。切换节奏变化仅体现在非默认配置下。

## 2026-12-04 — Projectiles 起点插值 + 渲染坐标约定复核

### 改进

- `Projectiles - Augustus`：预测线起点改用 `Render3DEvent.getPartialTicks()` 插值坐标（`lastTickPos + (pos-lastTickPos)*pt`），贴合实体在两 tick 间的实际渲染位置，消除 20tps 抖动；模拟步进与碰撞逻辑不变。

### 深度检查（渲染坐标约定，负结果）

- 确认 `RenderUtil.drawLine(x1..z2, Color, w)` **内部已减相机坐标**（`RenderManager.bUO/bUP/bUQ`），因此调用方必须传**世界坐标**。
- 复核 `Trajectories`、`Tracers`、`Projectiles` 的 `drawLine` 调用：均传世界坐标（实体/预测点 posX/Y/Z），**正确**；无“二次减相机”导致偏离世界的问题。
- 通知类模块（`EnderPearlNotify`/`BeverageNotify`）Nova 已有（combat/），无需重复移植；`CustomHitSound` 参考实现 `playHitSound()` 为空壳，跳过。

### 校验

- 双栈注册 622/622，PARITY_OK；`ProjectilesAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：插值只影响预测线起点观感，不改变物理近似与命中停止。

## 2026-12-04 — 共享字段跨线程可见性（真实 bug 续）

### 修复（真实 bug）

- 给「Netty 线程写、主线程读」的共享字段加 `volatile`，保证可见性/原子性（不推迟到下一 tick，保留低延迟）：
  - `BridgeInfo - RavenB4`：`enemy(String)/awaitingOpponent/started` —— S02 在 Netty 写，Tick/Render2D 主线程读（否则桥信息可能不显示/显示旧值/引用撕裂）。
  - `GommeMode - Augustus`（New 与 2 两个变体）：`pendingWindowId(int)` —— Netty 写，主线程 PreUpdate 读并清空（否则可能漏发/重发关窗包）。
  - `Fixes - Augustus`：`lastTeleportTime(long)` —— Netty 写，主线程 helper 读（long 非原子，撕裂会让“最近传送”判断抖动）。
- 说明：`NoRotateMessage` 的 `lastNotify` 读写均在同一个 Netty 监听内（无线程交叉），无需改动；`Velocity*/NameProtect/AntiBlind` 等只读包字段、不改状态，亦无需改。

### 深度检查（跨线程可见性）

- 逐个核对“Netty 写字段”的读取线程，只对确属跨线程者加 `volatile`，避免无谓改动。
- 上一轮已把 3 个命令队列模块（AutoPlay/AutoRegister/AutoRequeue）的“判定+入队”迁到主线程；本轮补上简单标志/时间戳的可见性。

### 校验

- 双栈注册 622/622，PARITY_OK；`BridgeInfoRavenB4`、`FixesAugustus` 两栈逐字节一致；`GommeModeNew/2` 两栈各自已有 Java21/Java8 语法差异（非本轮引入），本轮 `volatile` 改动两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：`volatile` 只增可见性保证，不改变读写逻辑与频率，行为等价更稳。

## 2026-12-04 — 修复命令队列模块的跨线程竞态（真实 bug）

### 修复（真实 bug）

- `AutoPlay - Augustus`、`AutoRegister - Augustus`、`AutoRequeue - RavenB4` 三者的 `PacketReceiveEvent` 监听在 **Netty 线程**执行，却直接读写 `wasDead/pending/runAt/lastCommand/lastSentAt/command/executeAt` 等普通字段；这些字段同时在主线程 `PreUpdateEvent` 读取/清空，构成数据竞争（字段无 volatile、无同步，可能导致命令漏发/错发/延迟异常）。按本仓库既定线程规则，把“判定与入队”整体包进 `MainThreadUtil.run(...)` 回主线程执行。三处均为仅调度到主线程，不改变原有发送逻辑与去重语义。

### 深度检查（跨线程审计）

- 扫描本会话新模块所有 `PacketReceiveEvent` 监听：`MainThreadUtil` 缺失且改写 `this.*` / 读 `thePlayer.*` 的命中 16 处，逐一分类——多数为纯读（NameProtect/AntiBlind/Velocity* 只读包字段、不改状态）；真正“Netty 写、主线程读”的队列类共 3 个（上述），已修；`GommeMode*`/`BridgeInfo`/`Fixes` 等写的是只在该监听内消费或下一 tick 主线程读取的字段，风险评估见后续专项。

### 校验

- 双栈注册 622/622，PARITY_OK；三个文件两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：切主线程后命令发送推迟到下一主线程帧（最多 1 tick），去重/延迟窗口按原 `now` 计算，不影响语义。

## 2026-12-04 — 移植 Projectiles（飞行投掷物落点预测）

### 新增模块

- `Projectiles - Augustus`（`render/ProjectilesAugustus`，Category.RENDER）：移植自 Augustus `Projectiles`。预测**世界中已飞行**的投掷物（箭/雪球/蛋/末影珍珠/经验瓶/喷溅药水/火球）落点轨迹并画线。逐类型开关 + 颜色/线宽/最大距离。
- 与 `Trajectories` 明确区分：Trajectories 预测“你手持即将扔出”的物品；本模块预测“已经飞出去”的实体。参考用专用 ProjectileSimulator + 高斯模糊描边；这里复用与 Trajectories 同源的 Vec3 步进 + `rayTraceBlocks`，每步命中方块即停（不穿墙），按类型近似重力/阻力（箭 0.05/0.99、火球 0/0.95、其它投掷物 0.03/0.99）。

### 深度检查（本轮审计，全部通过）

- 投掷物实体类存在性（javap）：EntityArrow/Snowball/Egg/EnderPearl/ExpBottle/Potion/Fireball/Throwable 均在 deobf 中。
- `RenderUtil.drawLine` 末参为 `Color`（非 argb int），已按 Trajectories 用法用 `ColorUtil.withAlpha(...)`。
- 客户端包构造审计：本会话新模块全部 C0x 构造参数顺序/语义正确（BugUp C04 xyz+onGround、BedNuker C07 status+pos+facing、Criticals C03(false) 等）。
- `Blink` pulse 延迟用 `MathUtil.l(wo(),wA())` 正确（非固定值）。
- Rise 基座 diff：Rise `module/impl` 493 个类文件，21 个 Nova 未含，但均为 `Mode` 子模式/`GuiNewChat` 覆写/空壳（NoPitchLimit、OldWTap 等），无可作独立模块移植者——基座侧同样饱和。
- 热路径扫描：per-frame 里的 loadedEntityList 扫描/分配集中在 ESP/HUD（固有），无异常。

### 校验

- 双栈注册 622/622，PARITY_OK；`ProjectilesAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5594 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）；jar 含 `ProjectilesAugustus.class`。

### 风险 / 未实机验证

- 未实机验证：物理为近似（尤其火球无重力/较大阻力），落点可能与服务端略有出入；只对距离玩家 maxDistance 内、未着地的投掷物模拟，步进上限 120，命中方块即停。

## 2026-12-04 — 移植 NoMiningTrace（挖方块忽略实体）

### 新增模块

- `NoMiningTrace - Augustus`（`player/NoMiningTraceAugustus`，Category.PLAYER）：移植自 Augustus `NoMiningTrace`。正在挖方块时，让准星射线忽略挡在前面的实体，实现“隔实体继续挖方块”（队友/怪站在方块前不再打断挖掘）。平时攻击实体不受影响。
- 实现依据：反编译 `EntityRenderer.getMouseOver` 确认——`MouseOverEvent` 派发后若监听者设置了命中结果（`event.a(hit)`），会直接覆盖 `objectMouseOver` 并跳过原版实体射线。故在 `playerController.getIsHittingBlock()` 为真时，用 `World.rayTraceBlocks` 重算纯方块命中并写回。
- 设置：`Only Pickaxes When Left-Clicking`（默认关）。deobf 无 `ItemPickaxe` 类，用物品 unlocalized 名含 "pickaxe" 近似判定镐子。

### 深度检查（本轮审计，全部通过）

- `MouseOverEvent` 派发点实测：`EntityRenderer.getMouseOver`，构造 (range,expand)，派发后读 dA/dB，`dC()`非空即覆盖 `field_71476_x` 并 return——`a(hit)` 语义确认可用。
- `PlayerControllerMP.getIsHittingBlock()`、`World.rayTraceBlocks(Vec3,Vec3,boolean,boolean,boolean)` 签名经 javap 核实。
- ModeValue `setDefault` 与 SubMode 列表一致性：全仓 0 不匹配。
- 兄弟模块引用（`this.e(X.class)`）与注册集：0 未注册引用。
- 注册集内聚：无 `@EventLink` 的 108 个类均为继承 Base 的变体（逻辑在基类），非空壳。

### 校验

- 双栈注册 621/621，PARITY_OK；`NoMiningTraceAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5593 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）；jar 含 `NoMiningTraceAugustus.class`。

### 风险 / 未实机验证

- 未实机验证：仅在“正在挖方块”时介入，纯方块射线用 event 当前 range；若同时装 Reach 会沿用其放大后的 range。默认行为等价原版之外的“透实体挖掘”。

## 2026-12-04 — 移植 AutoDisable（传送触发）+ 八项审计

### 新增模块

- `AutoDisable - Augustus`（`other/AutoDisableAugustus`，Category.PLAYER）：移植自 Augustus `AutoDisable` 核心。服务端 S08 位置纠正且“传送前坐标→目标坐标”距离超过阈值时，按勾选分类批量关闭已开启模块（进图/被 warp/被反作弊回拉时一键熄火）。默认关闭；六分类独立开关。
- 参考的 Expert 模式（逐模块延迟静默 N 毫秒再回滚）依赖其动态设置生成，Nova 值系统无法等价复刻，未列（已在类注释说明）。

### 深度检查（八项审计，全部通过）

- 线程安全：`PacketReceiveEvent` 在 Netty 线程派发（`NetworkManager`），故距离在 Netty 用传送前坐标计算，改模块状态经 `MainThreadUtil.run` 切主线程；重复 S08 幂等（已关模块跳过）。
- 重复别名 / 重复类名 / 非零默认键位冲突：全仓 0 冲突。
- 双栈注册集：逐类名 diff，619→620 两栈完全一致。
- 目录 vs `@ModuleInfo.category` 错配：新模块 0 错配。
- `NumberValue/BoundsNumberValue` 默认越界、min>max 反转：全仓 0。
- 监听体 `thePlayer.` 解引用缺判空：命中 4 处（Criticals/KillAura/FallView/HeadHitter），逐一核实均由 `shouldCrit()/worldReady()/active()/shouldHeadHit()` 内部判空，误报。
- 状态复位：`AutoPot` 等切槽均在处理内即时还原，无残留。

### 校验

- 双栈注册 620/620，PARITY_OK；`AutoDisableAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5592 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）；jar 含 `AutoDisableAugustus.class`。

### 风险 / 未实机验证

- 未实机验证：默认关闭，不影响常态；开启后死亡重生（S07+S08 到出生点，距离常 > 阈值）也会触发关闭，属预期“新生命熄火”。批量关闭在传送后下一主线程帧生效。

## 2026-12-04 — AutoSoup 延迟改回区间随机（真实保真 bug）

### 修复（真实 bug）

- `AutoSoup - Augustus`：`Delay before switch` / `Delay before click` / `Delay after` 三项原用单值 `NumberValue`（固定），但辅助方法 `randomTicks` 与类注释都写“随机延迟”，参考实现 `AutoSoup` 用的是 `RangeSetting`（各 1..2 tick 区间）。固定节奏易被看穿且与参考不符——改为 `BoundsNumberValue`（默认 1..2，范围 0..7），`randomTicks` 在 `[wo(),wA()]` 取整数随机。双栈同步。

### 深度检查（死设置扫描，覆盖本会话新增模块）

- 机器扫描新增模块的 Value 字段“声明但从未读取”情况，命中 5 条，逐条人工核实：
  - `FastStop` 的 `onGroundMode/inAirMode`：经局部变量 `mode` 使用，**误报**。
  - `AutoSoup` 的三个 delay：经 `randomTicks(...)` 使用，非死设置；但借此发现其“随机”语义未落地，已修（见上）。

### 校验

- 双栈注册 619/619，PARITY_OK；`AutoSoupAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5590 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）。

### 风险 / 未实机验证

- 未实机验证：延迟取值由固定 2 tick 变为 1~2 tick 随机，喝汤节奏略有抖动，属预期且更接近参考。

## 2026-12-04 — 移植 QuickTurn（一键转身）

### 新增模块

- `QuickTurn - Augustus`（`player/QuickTurnAugustus`，Category.PLAYER）：移植自 Augustus `QuickTurn`。按下即把配置的偏航/俯仰偏移（默认 Yaw 180°、Pitch 0°）叠加到真实视角，然后本模块自关（一次性）。
- 实现差异：参考挂在鼠标移动事件上、用计算鼠标增量的方式平滑转身；Nova 无鼠标增量事件，改为 `onEnable` 直接改 `player.pl / rotationPitch / rotationYawHead`，键位触发即生效、无需等鼠标移动。只改一次实角，自关后不回退、不影响后续手动转视角。
- 设置：`Yaw Offset`（−190..190，默认 180）、`Pitch Offset`（−90..90，默认 0），均按区间随机取值（`wv()`）。

### 深度检查

- 与旋转系统共存：`RotationComponent` 仅在 silent 旋转激活（`dj`）时才写 `player.pl/rotationPitch`；`dj=false` 时只读不写，故直接改实角不会被覆盖。
- 俯仰夹紧到 [−90,90]，偏航 `% 360` 归一，避免越界视角。
- 空守卫：`thePlayer/theWorld` 为 null（主菜单/初始化期）即自关，避免 NPE。
- 自关重入：`this.setEnabled(false)` 在 `onEnable` 内，为仓库既有模式；本模块无 `@EventLink` 监听，自关无副作用。

### 校验

- 双栈注册 619/619，PARITY_OK；`QuickTurnAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5590 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）；jar 含 `QuickTurnAugustus.class`。

### 风险 / 未实机验证

- 未实机验证：瞬间转身属一次大角度视角跳变（合法操作，等价于一次高速鼠标甩动）；如担心反作弊视角检测，可把 Yaw Offset 调小分批转。

## 2026-12-04 — 移植 Panic（按分类紧急关闭）

### 新增模块

- `Panic - Augustus`（`other/PanicAugustus`，Category.PLAYER）：移植自 Augustus `Panic`。按下后把勾选分类（Combat/Movement/Player/Render/Exploit/Ghost 六个独立开关）里所有**已开启**的模块一次性关闭，然后本模块自关（不常驻）。用于进服前/被查时“一键熄火”。
- 与已有 `Panic - Hydrogen`（无分类、关闭全部）不同：本模块按分类过滤，且遵循 Augustus 参考的“执行后自关”语义；不关自己、不关未开启的模块，避免多余 toggle 事件。模块管理器取 `Client.a.g().getAll()`，遍历快照安全。
- 异同说明：仓库已存在 `/panic` 命令与 `PanicHydrogen`，本模块按“按来源保留变体”策略新增，别名 `Panic - Augustus` 不冲突。

### 深度检查

- 空/边界：`Client.a`/`g()` 为 null 时直接自关，避免主菜单/初始化期 NPE。
- 重入：`this.setEnabled(false)` 在 `onEnable` 内自关，为本仓库既有模式（Plugins/ClickAssist 同款）；其他模块的 `setEnabled` 内部已 `try/catch`，单个模块 `onDisable` 抛错不会中断后续关闭与自关。
- 遍历安全：`getAll()` 返回新 ArrayList 快照，边 disables 边遍历不触发 CME。
- 分类：仅处理 COMBAT/MOVEMENT/PLAYER/RENDER/EXPLOIT/GHOST，SCRIPT/THEME/LANGUAGE/SEARCH 默认 false 跳过。

### 校验

- 双栈注册 618/618，PARITY_OK；`PanicAugustus.java` 两栈逐字节一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5589 VERIFY_ERR=0，LINK_ERR=35（外部平台 API，无 `com.alan` 链接错误）；jar 含 `PanicAugustus.class`。

### 风险 / 未实机验证

- 未实机验证：Panic 会在同一 tick 内触发多次 `ModuleToggleEvent`（每关一个模块一次），属预期；GUI 内按键触发时不会崩溃（逐个 try/catch 兜底）。

## 2026-12-04 — 事件派发顺序实测 + BoundsNumberValue 双重随机（真实 bug）

### 事件时序实测（负结果，记录以供后续模块参考）

- 反编译补丁后的 `EntityPlayerSP`（Forge 侧 `merged-mc` 字节码）确认每 tick 派发顺序：`func_70071_h_`(onUpdate) 头部 `PreUpdateEvent` → `super.onUpdate()` → 中段调用 `func_175161_p`(onUpdateWalkingPlayer) 头部 `PreMotionEvent` → `func_70071_h_` 尾部 `PostMotionEvent`。即 **PreUpdate → PreMotion → PostMotion**，同一 tick。
- `func_175161_p` 在 `PreMotionEvent` 派发后，用 `event.getPosX/getYaw/getPitch/getOnGround` 构造 C06/C04/C05/C03 出站包——**只有 PreMotion 里改旋转/坐标才会进包**；PreUpdate 里改坐标不会被本 tick 位置包读取。
- 据此核对本会话新模块选型：`NoFallAugustus`（PreUpdate 改 `onGround/motionY`，PacketSend 改 `C03.setOnGround`，条件 `fall>2` 非无条件）、`RotationRecorderAugustus`（PreUpdate 调 `RotationComponent.setRotations`，组件在 `onPreMotionEvent` 应用并写 `var1.setYaw/Pitch`）、`FastStopAugustus`（MoveInput/Tick/SafeWalk）、`AutoJumpAndRunAugustus`（MoveInput）、`PerfectHitAugustus`（Attack/PacketSend/PreUpdate）——**事件选择均正确，未发现时序 bug**。

### 修复（真实 bug）

- `BoundsNumberValue` 随机区间误用：`PerfectHitAugustus`（CPS、DCPS）与 `SaveMoveKeysAugustus`（Load Key Delay）把 `wv()` 当作 `MathUtil.l` 的下界。`wv()` 本身已是 `[wo(),wA()]` 的随机值，再当下界会**双重随机**，把均匀区间压成 `[rand,上界]`（分布严重偏向上界）。改为 `MathUtil.l(wo(), wA())` 取真正均匀区间。双栈同步。
- 说明：其余 `wv()` 直接当随机值使用（AutoTool/ThrowPots/NormalAutoClicker 等）语义正确，未改。

### 校验

- 双栈注册 617/617，PARITY_OK。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（约 1m30s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5587/5588，VERIFY_ERR=0，LINK_ERR=35（外部平台 API：ViaVersion/Bukkit/Bungee/Sponge/Nashorn，无 `com.alan` 链接错误；与基线 34 的 ±1 为 ViaVersion 类初始化顺序抖动，总数 5622 不变）。

### 风险 / 未实机验证

- 未实机验证：改后 CPS/DCPS 在区间内均匀取值，节奏更贴近参考实现；对反作弊行为无可观测变化。

## 2026-12-04 — AutoJumpAndRun 补关闭复位（真实 bug）+ 渲染坐标自查

### 修复（真实 bug）

- `AutoJumpAndRun - Augustus` 上一版加了 `Sprint`（移动时强制 `setSprinting(true)`），但**没有 `onDisable` 复位**——关闭模块后玩家身上会残留疾跑状态（表现为一直疾跑、手部姿势不对）。已补 `onDisable` 取消疾跑。

### 深度检查（渲染/坐标自查 + 关闭复位普查）

- **渲染坐标**：逐个核对本会话新模块的画框/画圈坐标——`MoveCircles`（静态方块用固定世界坐标减 `RenderManager.bUO/bUP/bUQ`，不做插值，正确；对照 `TargetCircle` 的实体插值写法确认差异合理）、`BlockMarker`（传世界坐标给 `drawBoundingBox`，其内部已减相机坐标）、`SkyWars`（用 `getDistanceToEntity` 距离，非屏幕距离）、`BedWars`（侧边栏用 `getObjectiveInDisplaySlot(1)`，1.8.9 语义正确，与参考 Raven 一致）、`MurderMystery`（`getHeldItem()` + `ItemSword`/`ItemBow` 判定，类均存在）——**未发现坐标/判定错误**。
- **关闭复位普查**：扫本会话 22 个新模块的静态字段与 `onDisable` 覆盖——无静态残留；仅 `AutoJumpAndRun` 存在“改玩家状态但不复位”，已修。

### 校验

- 双栈注册 617/617，`module` 子树 PARITY_OK；`AutoJumpAndRunAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m13s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5588，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未实机验证

- 未实机验证：疾跑复位后客户端会发一次取消疾跑包，服务端会看到一次状态变化（正常）。

## 2026-12-04 — AutoCraft 修正合成槽位布局（真实 bug）

### 修复（真实 bug）

- `AutoCraft - Augustus` 上一版把合成格当成 Container 的前 4 个 slot（0..3），**槽位布局是错的**：
  1.8.9 `GuiCrafting` 的 0 号槽是**产物槽**，1.. 才是合成格；
  2. 合成界面有两种：背包内 2×2（`new GuiCrafting(inv, world)`，容器共 41 槽）与工作台 3×3（`new GuiCrafting(inv, world, pos)`，共 46 槽）。
  现在按容器槽位数区分（≥46 判 3×3），合成格取 `GRID_START=1` 起的 4 或 9 格、匹配用 `InventoryCrafting(grid, 1, 2|3)` 视图，热键栏材料固定取 37..45（背包槽位在两个界面里都靠后，热键栏恒为 37..45）。
- 修复前会把产物槽当合成格、把背包主栏当热键栏，导致匹配与放置全错位。

### 深度检查（交互语义自查）

- 用 javap 核对本 jar 的实际 API：`PlayerControllerMP.sendUseItem(EntityPlayer, World, ItemStack)`、`windowClick(int,int,int,int,EntityPlayer)`、`attackEntity`——本会话新模块的调用签名均正确；`GuiContainer.inventorySlots` 是 `Container`（无 `getStackInSlot`），读取须走 `inventorySlots.get(i).getStack()`。
- 顺带核实 `ThrowPots` 的投掷路径（切槽后用该槽 stack 调 `sendUseItem`，等价于手持）语义正确。

### 校验

- 双栈注册 617/617，`module` 子树 PARITY_OK；`AutoCraftAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m31s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5588，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未实机验证

- 未实机验证：2×2/3×3 两种界面的槽位判定基于容器槽位数（41/46），若本 jar 的槽位总数与标准 1.8.9 不同则需调整；合成行为需实机确认。

## 2026-12-04 — AutoCraft 修正点击语义（真实 bug）+ 变体普查第二轮

### 修复（AutoCraft 真实 bug）

- `AutoCraft - Augustus` 上一版用 **shift 点击**把材料“放进”合成格——但在 2×2 界面 shift 点击是**直接合成**，语义错位（会把材料一次性消耗掉而非摆格）。
  改为：普通左键**拿起**物品（mode 0）→ 普通左键**放入**目标格（mode 0）→ 不匹配时 shift 点击撤回；撤回/清空仍用 shift（把格内物品退回背包是对的）。
- 该 bug 是本轮自查时发现的，属“自动化会丢物”的高危错误，已修复。

### 深度检查（变体普查第二轮 + 设置读取审计）

- **变体普查**（Myau/RavenB4/Augustus → Axtroxx）：逐功能列出现有变体，确认 `BedNuker/WTap/AutoBlockIn/TabGui/KillAura/…` 等已具备；Myau `Animations`（60 种动画模式，靠 mixin 改渲染）、`Notifications`（Axtroxx 已有通用 `NotificationComponent`）、`TargetHUD`（694 行）均判定为重复或需 mixin/HUD 基建，不移植。
- **设置读取审计**（扫“声明了但从不读”的设置）：126 命中逐个核实——绝大多数是 Value+子模式框架消费（`Disabler`/`Velocity` 等父模块的 ModeValue），`AutoSoupAugustus` 的三个 delay 是经 `randomTicks(value)` 传入（非直接 `.wo()`）实际有消费。**无新增真死设置**。

### 校验

- 双栈注册 617/617，`module` 子树 PARITY_OK；`AutoCraftAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m30s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5588，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未实机验证

- 未实机验证：点击序列改为“拿起→放下”后需实机确认合成行为正确（这是本轮修的核心）。

## 2026-12-04 — AutoCraft 补目标物品过滤 + 评估 SpeedBuilders/Baritone

### 改进

- `AutoCraft - Augustus` 新增 `Target Item`：填物品名（如 `diamond_sword`）后只合成该产物的配方，不再“能合什么合什么”，避免在背包里意外合成无关物品（不填则保持原行为）。

### 深度检查（重型缺口定性）

- `SpeedBuilders - RavenB4`：1253 行，依赖其 InfoHud/Overlay/文件 IO 与大量方块类（HUD/竞速统计/自动放置），不属可安全切分范围，不移植。
- `Baritone - Augustus`：模块体仅 25 行空壳，真正的寻路实现是外部库（仓库内无源码），无可移植内容，不移植。

### 校验

- 双栈注册 617/617（仅设置增加），`module` 子树 PARITY_OK；`AutoCraftAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m32s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5588，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未实机验证

- 未实机验证：物品名用内部名（如 `diamond_sword`），填错则不匹配任何配方（表现为不合成），不会误合。

## 2026-12-04 — 移植 AutoCraft（Crafter 安全子集，攻重型）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `AutoCraft - Augustus` | Augustus（Crafter 安全子集） | 在 2×2 合成界面自动摆材料并合成、产物取回背包。做法是**试探式填充**：逐格从背包逐个物品试放，用 `IRecipe.matches` 判定是否成立，成立则保留、否则撤回换下一个。`Delay`/`Only Empty Grid`/`Repeat` 可调 |

### 深度检查（重型模块的安全切法）

- 原版 Crafter 是“装备升级”逻辑（用更高阶材料重合成刀剑/护甲/鱼竿），依赖 `CraftingRecipePlanner`/`CraftingItemScorer`/`CraftingStepExecutor` 三个私有子系统；未复刻（已记录），这里只做通用单次自动合成，**不做升级挑选**。
- 配方的材料表在原版是**私有字段**（`ShapedRecipes.recipeItems` / `ShapelessRecipes.recipeItems`），拿不到，故改用公开 API（`IRecipe.matches`）反推；匹配时用 `InventoryCrafting` 2×2 视图包装当前容器（`GuiCrafting.inventorySlots` 是 `Container`，无 `getStackInSlot`，改读 `inventorySlots.get(i).getStack()`）。
- 安全边界：材料来自背包、产物回背包，全程等价交换，**不丢物**；材料不足时撤回已放入的物品保持背包原状；关闭模块时清空合成格（避免物品留在格子里）；`matches` 外包 try/catch（个别配方在空网格下会抛异常）。

### 校验

- 双栈注册 617/617，`module` 子树 PARITY_OK；`AutoCraftAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m32s）。
- jar 含 `AutoCraftAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5588，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未实机验证

- 未实机验证：试探式填充会多次点击（材料多时点击数上升），服务端可能看到异常的点击节奏；`Only Empty Grid` 开启时只在空网格合成；具体配方匹配依赖原版 `matches` 的判定，与真实玩家操作一致但未实测。

## 2026-12-04 — Particle 改数据驱动，覆盖全部粒子类型

### 改进（保真对齐）

- `Particle - Augustus` 改为**数据驱动**：不再是固定的 6 种粒子，而是
  - `Particles`：逗号分隔的粒子名列表，可用本 jar `EnumParticleTypes` 的**全部 47 种**（FLAME / CRIT_MAGIC / PORTAL / SPELL / SNOWBALL / SLIME / HEART / BLOCK_CRACK …）；
  - `Delays`：按同一顺序给每种粒子的间隔毫秒（留空则用 `Default Delay`，默认 250ms）；
  - `Only While Moving` 保留。
- 参考实现为每种粒子生成“开关 + 延迟”两个设置项（约 90 项），Nova 无动态设置；这里用两个列表设置表达同一能力，覆盖面比参考更广且不拖慢 GUI。

### 深度检查

- 粒子名解析走 `EnumParticleTypes.values()` 精确匹配（忽略大小写），非法名跳过不抛异常；列表变更即清空生成计时缓存；每 tick 只按列表长度循环（无世界扫描）；4 设置全消费。

### 校验

- 双栈注册 616/616（仅设置重构），`module` 子树 PARITY_OK；`ParticleAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m34s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5587，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未实机验证

- 未实机验证：粒子名需按枚举名填写（如 `CRIT_MAGIC`，不是 `critMagic`），填错会静默跳过；生成位置在脚下 0.05，与参考一致。

## 2026-12-04 — FastStop 补 Legit 模式（保真对齐，核心模式补齐）

### 改进（保真对齐）

- `FastStop - Augustus` 补齐参考缺失的 **Legit 模式**（此前只有 None/Unlegit/Unlegit Edge）：地面与空中模式各自增加 `Legit`。
- Legit 做法与参考一致的核心：松键瞬间记录惯性方向与位置 → 枚举 3×3 输入组合 → 用**简化运动学**（速度+输入加速、落地摩擦 0.91 衰减、预测 8 tick 后落点）选最接近停止原点的组合 → 通过 `MoveInputEvent` 施加该输入抵消惯性；预测落点越过原点即判定停止完成。
- 参考实现用的是完整物理预测器（`PlayerUtil.predictPlayerPosition`），Nova 无此工具，这里用足够接近的近似实现（已在源码注释说明差异）。

### 深度检查

- Legit 只在 `MoveInputEvent`（主线程）改输入，不动 motion/位置；`stopCompleted`/`initialMotion*`/`stopOrigin*` 在 `onDisable` 复位；每 tick 只算 9 次预测（O(1)，无世界扫描）。

### 校验

- 双栈注册 616/616（仅模式增加），`module` 子树 PARITY_OK；`FastStopAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m43s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5587，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未实机验证

- 未实机验证：简化预测与原版物理预测存在偏差，选出的抵消输入可能不是最优（表现为停得比预期滑一点）；摩擦/加速常量取 1.8.9 常用值（0.91 / 0.026），未实机标定。

## 2026-12-04 — MLGHelper 补百分比定位与缩放（保真对齐）

### 改进（保真对齐）

- `MLGHelper - Augustus` 补参考的定位设置：`PosX`/`PosY`（屏幕百分比 0–100，文字水平居中于该 X）、`Scale`（0.5–4，字号随缩放变化）。此前固定在屏幕中部，现与参考一致可自由定位。

### 深度检查

- 绘制只读自身计算结果与 `ScaledResolution`，无世界扫描；字号由 `Scale` 换算后取整；6 设置全消费。

### 校验

- 双栈注册 616/616（仅设置/绘制调整），`module` 子树 PARITY_OK；`MLGHelperAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m34s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5587，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未实机验证

- 未实机验证：百分比定位与缩放后的文字对齐需实机确认（参考用 GL 缩放，这里用字体字号换算，缩放观感略有差异）。

## 2026-12-04 — SaveMoveKeys 对齐参考快照时机（保真对齐）

### 改进（保真对齐）

- `Save Move Keys - Augustus` 按参考实现修正两点：
  - **快照时机**：参考是在 **GUI 打开期间**保存 5 个移动键的按下状态与 pressTime（此前我们在无 GUI 时快照，语义相反——GUI 打开期间正好是玩家松手/切面板导致状态被清的时刻）；
  - **恢复延迟**：`Load Key Delay` 改为区间随机（tick，参考为 `RandomizedRangeSettings` 0–5）。
- 仍保留“物理键仍按住才恢复”的保护，避免键已松开被重新粘死；换世界（S07）清空快照。

### 深度检查

- 快照/恢复只读 `KeyBinding` 状态与 `GameSettings.isKeyDown`（主线程 `TickEvent`），不跨线程；`reset()` 清 restoring/ticks/lastOpen/restoreAt；1 设置全消费。

### 校验

- 双栈注册 616/616（仅设置/逻辑调整），`module` 子树 PARITY_OK；`SaveMoveKeysAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m31s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5587，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未实机验证

- 快照时机改为“GUI 打开时”后，若某版本在 GUI 打开时已把键状态清零，快照到的即“未按下”，恢复时等于不恢复——需实机确认该行为；未实机验证。

## 2026-12-04 — ThrowPots 补两段随机延迟（保真对齐）

### 改进（保真对齐）

- `ThrowPots - Augustus` 补参考实现的投掷节奏：改为**分三阶段**——切到药水槽 → 等 `Delay Between Switch And Click`（区间）→ 投掷 → 等 `Delay To Switch To Original Slot`（区间）→ 切回原槽；两段延迟均为区间随机（`BoundsNumberValue`），与参考的 `RandomizedRangeSettings` 语义一致。
- 顺带补上关闭时的槽位还原（`onDisable` 切回原槽），避免关闭模块后玩家手持停在药水槽——这是上一版“立即切回”逻辑换成延迟切回后必须补的复位路径。

### 深度检查

- 阶段机只在主线程 `PreUpdate` 推进（收包线程不碰槽位）；每阶段失败即 `reset()`；`reset()` 同时清队列/阶段/原槽；`onEnable`/`onDisable` 均复位；14 个键位设置 + 2 个延迟设置全消费。

### 校验

- 双栈注册 616/616（仅设置/逻辑增加），`module` 子树 PARITY_OK；`ThrowPotsAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m12s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5587，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：延迟切回期间手持药水约 50–250ms（参考同量级），可能被服务端判定为“使用物品时机异常”；可在延迟设为 0 时退回即时投掷。

## 2026-12-04 — PerfectHit 补随机节奏（保真对齐）

### 改进（保真对齐）

- `PerfectHit - Augustus` 补参考实现的三项节奏控制：
  - `CPS` 改为区间随机（`BoundsNumberValue`），点击间隔按随机 CPS 计算；
  - `CPS Recalculate Delay`（区间）——每隔一段随机时间重算一次 CPS/Delays，避免固定节奏被反作弊识别；
  - `DCPS`（区间）——在 CPS 间隔之外再叠加一段随机延迟。
- 参考的「对 Blaze 降低 CPS」未复刻：此 jar 不含 `EntityBlaze`（连烈焰人实体都没有），无法按目标类型判定（已记录）。

### 深度检查（保真对照法）

- 本轮起把「与参考逐模块对照设置/模式数量」作为固定检查项：先对比 `FastStop`/`PerfectHit`，定位 `NoFall`（上轮已补）与 `PerfectHit`（本轮）两处被简化过头的地方并补齐；`FastStop` 对照结果为模式集合一致（None/Unlegit/UnlegitEdge，Legit 仍因需位置预演未做）。
- 参考 `RandomizedRangeSettings`（区间随机 + 不连续取值）在 Nova 的等价物为 `BoundsNumberValue`（`wv()`=下界、`wA()`=上界），本轮即用它实现参考的区间随机语义。

### 校验

- 双栈注册 616/616（仅设置增加），`module` 子树 PARITY_OK；`PerfectHitAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m33s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5587，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：随机 CPS/Delays 的实际手感与是否降低被识别概率需实测；`DCPS` 区间上界 20ms 叠加后点击间隔会明显变长，属预期。

## 2026-12-04 — NoFall 补 Blink（保真对齐）+ 参考缺口再核

### 改进（保真对齐）

- `NoFall - Augustus` 补参考实现的 `Blink` 出站部分：`Blink Outgoing` 开启且坠落超过 `Blink Start Fall Distance`（且已进服 100 tick）时扣住出站包，100ms 后原样重发；关闭模块时把扣留的包全部重发（避免少收包导致服务端位置不同步）。
- 参考实现的 Blink **入站**部分（延迟收包后重放）依赖 Nova 没有的“包重放”钩子，未复刻（已在源码注释说明）。

### 深度检查（参考缺口再核 + 保真对照）

- 与参考逐模块对照设置数量，发现 `NoFall` 是本会话移植里被简化最多的一处（参考 5+ 设置，我们 2），本轮补齐 Blink 相关设置。
- 继续核 Augustus 剩余缺口：`RSlashVoid`（用煤炭块铺螺旋路径，会改他人地图，属破坏性玩法，不移植）、`JobSystemBreaker`（依赖 Nova 无的 `EventRenderBlock` 渲染方块事件）、`AutoEagle`/`SmartClicking`（点击注入/鼠标模拟）、`Range`（逐 tick 位置预演）——均为重型或缺钩子，不做。

### 校验

- 双栈注册 616/616（设置增加不改变模块数），`module` 子树 PARITY_OK；`NoFallAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m32s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5587，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：Blink 扣包 100ms 的实际手感与是否被服务端判超时需实测；入站 Blink 未做，故与参考不等价（已记录）。

## 2026-12-04 — 移植 Particle（脚下粒子）+ 状态复位深查

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `Particle - Augustus` | Augustus | 走路时在脚下生成指定粒子，6 种粒子（火焰/Crit/烟雾/水花/传送门/音符）各带开关 + 独立延迟毫秒，可叠加；`Only While Moving` 可关。原版遍历全部 `EnumParticleTypes` 生成数十个开关，这里取 6 种常用粒子，避免几百个设置项拖慢 GUI |

### 深度检查（状态复位）

- 审计「改按键/改 currentItem 但无复位路径」的模块：命中 5 个候选，逐一核实后确认 **无真实脏状态**——`AnnoyMoonLight` 切槽后立即切回原槽；`AutoSwapBase`/`AutoWeaponMoonLight`/`AutoSwapRavenB4` 语义就是“持续手持目标物品”；`ClutchNoFall` 为泼水后保持水桶。
- 审计「有可变状态但无 `onEnable` 复位」的 173 个模块：绝大多数是时间戳/计数（重开无碍）；带 `previousSlot` 的恢复类（`AutoToolAugustus`/`AutoToolRavenB4`/`AutoLadderRavenB4`）均有还原逻辑 + `onDisable`。

### 校验

- 双栈注册 616/616，`module` 子树 PARITY_OK；`ParticleAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m32s）。
- jar 含 `render/ParticleAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5587，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：粒子生成位置/频率需实机确认；6 种为参考实现的子集（原版更多），已在源码注释说明。

## 2026-12-04 — 移植 ThrowPots（按键投掷药水）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `ThrowPots - Augustus` | Augustus | 按下对应键码即在热栏找到该药效的喷溅药水并投掷（切槽→`sendUseItem`→切回）。12 种药效各有独立键位（再生/加速/毒/抗火/治疗/夜视/虚弱/力量/缓慢/跳跃/伤害/水下呼吸/隐身）。原版用动态键位绑定+静默切槽+点击注入+随机延迟队列；Nova 无动态设置与点击注入，改为固定键码（NumberValue）+真实切槽+立即投掷 |

### 深度检查

- 键码 0 视为未绑定（12 个键位默认 0，避免误触发）；只在 in-game 响应；`Instant` 开启时投掷后立即切回原槽，避免手持残留；每次仅扫 9 格热栏，无背包全扫；14 设置全消费。
- 与既有 `AutoPot`（自动治疗）独立：AutoPot 按血量自动喝，ThrowPots 按键手动指定药效。

### 校验

- 双栈注册 615/615，`module` 子树 PARITY_OK；`ThrowPotsAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m31s）。
- jar 含 `ThrowPotsAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5586，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：药水 id 与 1.8.9 一致（再生 10 / 加速 1 / 毒 19 / 抗火 12 / 治疗 6 / 夜视 16 / 虚弱 18 / 力量 5 / 缓慢 2 / 跳跃 8 / 伤害 7 / 水下呼吸 13 / 隐身 14），未在客户端实测；键码需查表填数字。

## 2026-12-04 — 移植 MLGHelper（极限落地高度提示）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `MLGHelper - Augustus` | Augustus | 手持蜘蛛网/水桶时，朝准星方向方块计算落差高度，按参考的高度表分类提示 `WALK/JUMP/BOTH/IMPOSSIBLE`（屏幕中部）。`Min Distance`/`Max Distance`/`Color` 可调。落差表（走 46 档、跳 43 档、两者 9 档）与参考实现一致 |

### 深度检查（Java 8 兼容 + 混淆字段）

- 编译抓到两处本 jar 差异：`Items.web` 不存在（改用 `Item.getItemById(30)`，与参考同法）；`Stream.toList()` 是 Java 16+（Forge 为 Java 8），改为手工装箱的 `toSet(int[])` 辅助方法——再次命中「Nova→Forge 需转 Java 8 语法」规则。
- 只读玩家坐标/准星射线与方块状态，无世界扫描；3 设置全消费；高度表用 `Set&lt;Integer&gt;` 预建，渲染每次只做集合查找。

### 校验

- 双栈注册 614/614，`module` 子树 PARITY_OK；`MLGHelperAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m31s）。
- jar 含 `MLGHelperAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5585，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证（无图形）：屏幕中部文字位置/字体对齐需实机确认；高度表为参考实现原值，与实际 MLG 水桶机制一致的假设未实测。

## 2026-12-04 — 移植 NoFall（Augustus 变体）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `NoFall - Augustus` | Augustus | 摔落免疫四模式：`OnGround`（坠落超阈值把 C03 的 onGround 置真）、`Stop`（motionY 归零 + onGround 标记 + fallDistance 清零）、`AAC3`（位置包 Y 传 NaN + fallDistance 置极大值）、`Verus`（普通 C03 置 onGround；若已是位置/视角包则取消并补发 NaN 位置包）。原版 Collision/Legit/Blink 依赖 RotationEngine/SilentSlotManager/碰撞箱事件，未复刻（已记录） |

### 深度检查

- 出站改写只动包字段（`setOnGround`）与本地 `fallDistance`/`motionY`，不越线程；`AAC3`/`Verus` 取消原包后用 `PacketUtil.send` 补发 NaN 位置包；关闭时复位 `fallDistance`；2 设置全消费；与既有通用 `NoFall`（Spoof/NoGround/Vulcan…）并存不冲突。

### 校验

- 双栈注册 613/613，`module` 子树 PARITY_OK；`NoFallAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m33s）。
- jar 含 `NoFallAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5584，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：`NaN` 位置包与 `fallDistance` 极值是反作弊敏感做法，部分服务端/反作弊可能直接判作弊；建议仅在可信服使用。`Stop` 模式最激进（空中悬停感）。

## 2026-12-04 — 回归验证（移植饱和状态）

- 全量审计当前 612 注册模块：别名 0 冲突、0 重复注册；死设置 Nova=Forge=2391 声明、31 个命中全部为 Value+子模式误报；Nova↔Forge 设置集 0 漂移；996 文件两栈一致。
- 结论：开源参考集（Augustus/RavenB4/Myau/Rise）中「可直接忠实移植的自包含模块」已全部落地；剩余为重型子系统（Crafter/Baritone/Telly/SpeedBuilders）、Nova 缺失注入钩子的 mixin/相机/GUI/渲染类、Hypixel 专用项——强行移植会成空壳/半成品/脱同步，按红线不做。待实机验证。

## 2026-12-04 — 深度检查：移除 2 个死占位模块（未注册）

### 发现 / 处理

- 扫描“已注册但无 `@EventLink` 且无 ModeValue 子模式”的模块，发现 `ItemPhysics`（11 行）、`NoCameraClip`（11 行）为**空体、无任何消费方**（全仓库仅 import/register），违反“禁止占位模块”红线。
- 二者所需实现分别是掉落物实体渲染、第三人称相机不裁剪，均依赖 Nova 未暴露的渲染/相机注入钩子，无法忠实实现。
- 处置：**两栈从 `ModuleManager` 取消注册（去 import + 去 register），保留源文件作为历史遗留类（不编译进功能、不注册），与项目既有“历史遗留类保持未注册”惯例一致。** 类文件仍在 jar 中但不激活。

### 校验

- 双栈注册 612/612（614→612），`module` 子树 PARITY_OK。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m34s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5583，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- GUI/命令里不再出现这两个空模块；无行为变化（此前它们本就无功能）。

## 2026-12-04 — 移植 MoveCircles（脚下扩散圆环）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `MoveCircles - Augustus` | Augustus | 地面水平移动时每隔 `Ticks Between` 在脚下生成向外扩散、渐隐的圆环（GL_LINE_LOOP 相机相对绘制）。`Circle Radius`/`Circle Width`/`Animation Time`/`Color` 可调。原版多缓动/淡出/循环变色统一简化为 ease-out + 线性淡出 + 固定色（已记录） |

### 深度检查

- 画圈用相机相对坐标（`RenderManager.bUO/bUP/bUQ`）、64 段 cos/sin 预算表；圆圈上限 64、超时移除；GL 状态成对 push/pop 与 lineWidth 还原；5 设置全消费；纯客户端渲染，不触碰移动。

### 校验

- 双栈注册 614/614，`module` 子树 PARITY_OK；`MoveCirclesAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m35s）。
- jar 含 `MoveCirclesAugustus`(+`$Circle`)。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5583（+2），VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证（无图形）：圆环位置/大小/透明度需实机确认；缓动为统一 ease-out（原版可选多曲线）。

## 2026-12-04 — MovementRecorder 补 Only While Moving + 同名类审计

### 改进

- `MovementRecorder - Augustus` 新增 `Only While Moving`（默认关）：开启时只记录有移动输入（前后/左右/跳/潜行）的帧，避免静止挂机时帧表被空帧填满导致回放起点错位。消费即记录分支。

### 深度检查（同名类跨包）

- 扫描 `module/impl` 全部类的简单名：**0 个跨包同名类**——不会有 import 二义/错用风险。

### 校验

- 双栈注册 613/613，`module` 子树 PARITY_OK；jar 86,353,793 B。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m31s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5581，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证；`Only While Moving` 记录的是“有输入”的帧，静止但受外力（击退/水推）时那段不会被记录，回放会跳过——按需开启。

## 2026-12-04 — 移植 BedWars（床状态 HUD 核心）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `BedWars - RavenB4` | RavenB4 | 从侧边栏（display slot 1）镜像带床状态标记（✔/✖）的行，可拖拽常驻显示队伍/床存活，`Max Lines`/`Color` 可调。只镜像服务端真实下发的行，其他模式无此类行时不显示（不误报）。原版积分板队伍解析与定位未做 |

### 深度检查

- 侧边栏读取在节流的 `TickEvent`（每 10 tick）、`try/catch` 兜底（异常不刷屏）；渲染只读缓存行；换世界/关闭清空；3 设置全消费；不触碰物品/移动，纯只读 HUD。

### 校验

- 双栈注册 613/613，`module` 子树 PARITY_OK；`BedWarsRaven.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m35s）。
- jar 含 `BedWarsRaven.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5581，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证（无图形）：依赖 Hypixel 式 ✔/✖ 床标记；其它记分板格式下 HUD 为空（不误报）。坐标/字体对齐需实机确认。

## 2026-12-04 — 移植 Ping（延迟 HUD）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `Ping - RavenB4` | RavenB4 | 可拖拽 HUD 显示自身当前延迟（取 tab 列表 `NetworkPlayerInfo.getResponseTime()`），未知显示 `?`。`Color` 可调。Interface/SessionStats 未显示 ping，此为独立 HUD |

### 深度检查

- 渲染回调只读自身 `NetworkPlayerInfo`，无扫描；`hideGUI`/无玩家/无网络处理器跳过；2 设置（位置/颜色）全消费。

### 校验

- 双栈注册 612/612，`module` 子树 PARITY_OK；`PingRaven.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m32s）。
- jar 含 `PingRaven.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5580，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证（无图形）：坐标/字体对齐需实机确认；ping 取 tab 信息，列表未刷新时可能短暂显示旧值/`?`。

## 2026-12-04 — 移植 BlockMarker（方块路点）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `BlockMarker - Augustus` | Augustus | 按 `Key (code)` 把准星指向的方块标记为路点，3D 画框常驻；`Max Markers` 超出淘汰最早，`Clear On World Change` 换世界清空，`Color` 可调。与 Breadcrumbs（移动轨迹）不同，是玩家手动放置的静态路点 |

### 深度检查

- 标记动作在 `KeyboardInputEvent`（主线程）、仅 in-game、键码 0 忽略、同键 300ms 去重；`markers.contains` 去重；渲染只在缓存列表上画框，无方块扫描；4 设置全消费。

### 校验

- 双栈注册 611/611，`module` 子树 PARITY_OK；`BlockMarkerAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- jar 含 `BlockMarkerAugustus.class`、无重复 `render/BridgeInfoRaven`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5579，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证（无图形）：画框坐标/按键响应需实机确认；路点在内存、重启丢失；键码需查表填数字。

## 2026-12-04 — 拦截重复模块 BridgeInfo（未改动产物）

- 移植 `BridgeInfo - RavenB4`（对手名/距离 HUD）时，别名审计发现仓库已存在同功能模块 `BridgeInfoRavenB4`（alias `BridgeInfo - RavenB4`，含对手/球门距离/方块数），新增版为**重复**——已删除并回滚 import/register。
- 复核：双栈 610/610、`PARITY_OK`、jar 仅含 `BridgeInfoRavenB4.class`、H3/H4 VERIFY_ERR=0（产物与上轮 Hotkeys 一致，未变化）。
- 结论：`BridgeInfo` 已有实现，不再重复移植；后续新增前先跑前缀/别名审计，避免重复。

## 2026-12-04 — 移植 Hotkeys（按键聊天宏）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `Hotkeys - Augustus` | Augustus | 自定义“按键→聊天文本”宏：按 `Key N (code)` 发送 `Text N`（如 /lobby、报点）。Nova 无动态设置/KeybindValue，固定 3 槽、键码用数字（0=未绑定）；同键 500ms 内只触发一次防连发 |

### 深度检查

- 仅 in-game（`getGuiScreen()==null`）响应；键码 0/空文本不发；6 个设置（3×键码 + 3×文本）全消费；收键盘事件主线程，`sendChatMessage` 安全。

### 校验

- 双栈注册 610/610，`module` 子树 PARITY_OK；`HotkeysAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m33s）。
- jar 含 `HotkeysAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5578，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：键码需用户查表填数字（无按键选择器，参考实现有）；固定 3 槽为适配 Nova 设置系统；连发去重 500ms 可能对数值键码的浏览器键重复事件略有影响（可忽略）。

## 2026-12-04 — 移植 SkyWars（敌方 HUD 核心）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `SkyWars - RavenB4` | RavenB4 | 按距离列出最近 `Enemies` 个玩家（名字+距离，力量药水生效标记 `[STR]`），`Position` 可拖拽、`Color` 可调。与 `Radar`（相对位置小地图）不同，是文本名单。原版 Time-warp 幽灵渲染与 Hypixel bridge 计分板判定未复刻；不做服务器判定，附近有玩家即显示 |

### 深度检查

- 渲染回调只读 `playerEntities`（≤ 数十人）并排序取前 N，无方块扫描；`hideGUI`/空世界跳过；5 设置（位置/数量/距离/力量/颜色）全消费。

### 校验

- 双栈注册 609/609，`module` 子树 PARITY_OK；`SkyWarsRaven.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m31s）。
- jar 含 `SkyWarsRaven.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5577，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证（无图形）：HUD 坐标/字体对齐需实机确认；不做服务器/模式判定，任何场景有玩家即显示，可手动关闭。

## 2026-12-04 — AutoJumpAndRun 补疾跑 + 双栈设置集一致性审计

### 改进

- `AutoJumpAndRun - Augustus` 补上 “AndRun” 语义：新增 `Sprint`（默认开），移动时 `setSprinting(true)` 强制疾跑；仍保留撞墙跳/跨坑跳。

### 深度检查（双栈设置集一致性）

- 逐模块比较 Nova 与 Forge 的 `Value` 字段名集合（Boolean/Number/Bounds/Mode/Color/Drag/String/List）：**0 处不一致**——两栈设置完全对齐，未出现“某侧漏加/漏删设置”的漂移。

### 校验

- 双栈注册 608/608，`module` 子树 PARITY_OK；jar 86,339,701 B。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m33s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5576，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 强制疾跑可能与“仅前进才疾跑”的原版手感有差异，可关 `Sprint` 关闭；未实机验证。

## 2026-12-04 — 分类/按键审计 + 修正 AutoReconnect 包位置

### 深度检查

- **默认按键冲突**：解析全部模块 `@ModuleInfo.keyBind`，非 0 值无重复——无“两个模块默认同键”冲突。
- **分类/包不一致**：只命中 `render/AutoReconnect.java`（注解 `Category.PLAYER`，却在 render 包）。功能上 GUI 按注解归 PLAYER 正确，但包位置误导、违反“落对应分类包”的约定。

### 修复

- 将 `AutoReconnect`（踢出自动重连）从 `module/impl/render` 移到 `module/impl/player`（改 `package` 行 + 两栈 `ModuleManager` import），行为/别名/注册不变；jar 内类由 `impl/render/AutoReconnect` 变为 `impl/player/AutoReconnect`。

### 校验

- 双栈注册 608/608，`module` 子树 PARITY_OK。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m32s）。
- jar 仅含 `impl/player/AutoReconnect.class`（无 render 版）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5576，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 纯位置调整，无行为变更；配置按模块名保存，不受包路径影响（未实机验证配置迁移，但键名未变）。

## 2026-12-04 — 移植 MurderMystery（轻量版）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `MurderMystery - RavenB4` | RavenB4 | 每 `Scan Delay` tick 扫在场玩家手持物：持剑视为凶手、持弓视为侦探，首次发现聊天提示（每人每次入场只报一次）。换世界/关闭清空已报集合。原版多服武器名集合 + ItemESP/渲染框/InfoHud 画身份未复刻（依赖其渲染/HUD 基建） |

### 深度检查

- 扫描节流（`tick % ScanDelay`）、跳过自己/死亡、`reported` 去重；2 个告警开关 + 扫描间隔全有消费方；不含渲染线程扫描。

### 校验

- 双栈注册 608/608，`module` 子树 PARITY_OK；`MurderMysteryRaven.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m33s）。
- jar 含 `MurderMysteryRaven.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5576，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：以“手持剑/弓”判定身份，对持道具刀/自定义物品的玩法可能误判或漏判；仅在服务端把武器下发到玩家手持时有效。

## 2026-12-04 — 移植 RotationRecorder（内存版）+ 热路径巡检

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `RotationRecorder - Augustus` | Augustus | `Record` 记录每 tick 视角（yaw=`pl`/pitch）到内存帧表（上限 6 万）；`Replay` 按序经 `RotationComponent.setRotations(..., Speed, MovementFix.NORMAL)` 重新施加，模拟真实转身曲线，`Loop` 可循环。与 `MovementRecorder`（回灌 movementInput+原始视角）不同，本模块只走旋转系统。原版落盘数据集 + Bezier 引擎 + 目标筛选未复刻 |

### 深度检查（热路径巡检）

- 扫全部含 `Render2D/Render3D` 监听器且读 `getBlockState` 的模块：逐一确认实际世界扫描都在节流的 `TickEvent` 中、渲染只画缓存——
  `HoleESP`（每 10 tick 扫）、`NewChunks`（包事件维护 + 每 60 帧淘汰）、`BlockESP`（每 ScanDelay tick 扫）、`OreESP/XRayBase/BedESP/BedPlates`（MutableBlockPos + tick 刷新）均合规；无渲染线程每帧全量方块扫描。

### 校验

- 双栈注册 607/607，`module` 子树 PARITY_OK；`RotationRecorderAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m34s）。
- jar 含 `RotationRecorderAugustus`(+`$Angle`)。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5575（+2 类），VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：回放经旋转系统有 `Speed` 平滑，与原始逐 tick 角度不完全一致；帧表内存、重启丢失；回放会占用旋转系统（退出即释放）。

## 2026-12-04 — 移植 AutoPlay（命令模式子集）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `AutoPlay - Augustus` | Augustus | 死亡后重生（S07 且死前血量为 0）时，按所选服务器/模式的 `Delay` 发送对应 `/play` 命令自动开下一局：Hypixel 普通/疯狂、UniversoCraft 空岛、Gamster 空岛/床战。用“死前死亡标记”门控，避免维度切换/首次进入误触发。原版菜单点击类模式（Minemen/Gomme/Kitpvp，依赖 Chest GUI 点击+静默切槽）未复刻 |

### 深度检查

- 触发条件＝`wasDead`（血≤0 后）∩ 收到 S07，避免换维度时误发 `/play`；`None` 模式不发；命令投递放主线程 `PreUpdate`（收包只在 Netty 写 pending）；换世界/关闭清状态。2 设置全消费。

### 校验

- 双栈注册 606/606，`module` 子树 PARITY_OK；`AutoPlayAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m34s）。
- jar 含 `AutoPlayAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5573，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：各服 `/play` 子命令需与服务端实际匹配（命令取自参考实现，可能随服务器版本变化）；死亡即退出/不掉落重生的场景不会触发。

## 2026-12-04 — 移植 MovementRecorder（内存录制/回放）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `MovementRecorder - Augustus` | Augustus | `Record` 把每 tick 的移动输入（前后/左右/跳/潜行/疾跑）与视角（yaw=`pl`/pitch）记入内存帧表（上限 6 万帧）；`Replay` 按序回灌到 `movementInput` 与视角复现走位（同地形确定性复现），`Loop` 可循环。换世界/关闭清空。原版落盘 json 数据集 + 按周边方块签名自动匹配回放 + Timer 调速未复刻（无文件子系统） |

### 深度检查（混淆字段）

- 编译期抓到 `rotationYaw` 在本 jar 不存在——yaw 字段被混淆为 `pl`（`public float pl;`，与 HANDOFF 记录一致），pitch 为 `rotationPitch`。已全部改用 `pl`，编译通过。再次印证「先 javap 再写」。

### 校验

- 双栈注册 605/605，`module` 子树 PARITY_OK；`MovementRecorderAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m35s）。
- jar 含 `MovementRecorderAugustus`(+`$Frame`)。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5572（+3 类），VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：回放依赖“同地形 + 同起始状态”才能确定性复现；录制帧表在内存，重启丢失；回放期间直接写 `movementInput` 与视角会覆盖玩家操作（退出 Replay 即恢复）。

## 2026-12-03 — 移植 AutoJumpAndRun

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `AutoJumpAndRun - Augustus` | Augustus | 移动中在地面撞到水平障碍自动起跳（跑酷/上台阶）；`Jump On Gap` 打开时，移动方向前方脚下一层为空气（矮坑/沟）也起跳。`Only While Moving`、`In Inventory` 可调。与 `AutoJump`（黏液/台阶/半砖专用）互补。原版自动转头找羊毛块与 license 校验未复刻 |

### 深度检查

- `jumpOnGap` 用速度方向归一化取前方 0.6 格、脚下一层取样，速度为 0 时跳过，避免原地瞎跳；3 个设置全有消费方；`MoveInputEvent.setJump` 走原版输入流程。

### 校验

- 双栈注册 604/604，`module` 子树 PARITY_OK；`AutoJumpAndRunAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m41s）。
- jar 含 `AutoJumpAndRunAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5569，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：`isCollidedHorizontally` 取自上一 tick 状态；跨坑跳仅在下落前（脚下一层为空气且仍 onGround）触发，深坑/高差大时不一定安全。

## 2026-12-03 — 移植 ExplosionModifier + NumberValue 越界审计

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `ExplosionModifier - Augustus` | Augustus | 附近 5 格内爆炸后 200ms 内，按 `XZ Multiplier`/`Y Multiplier` 缩放自身随后下发的速度包（S12），控制爆炸连带击退。只改包内 motion 字段（收包线程安全），限 entityID 为自身避免缩放他人导致画面回拉。原版还直接缩放 S27 爆炸包 motion，但本混淆 jar 的 S27 只有取值（`func_149149_c/d/e`）无 setter，无法安全改写，按规则记录后省略 |

### 深度检查（NumberValue 越界审计）

- 扫描全模块 `new NumberValue(name, this, default, min, max, step)`：校验 `min<=default<=max`、`min<=max`、`step>0`。结果 **0 处越界/非法步长**。

### 校验

- 双栈注册 603/603，`module` 子树 PARITY_OK；`ExplosionModifierAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m40s）。
- jar 含 `ExplosionModifierAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5568，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：仅在爆炸后 200ms 窗口内、且 S12 为自身时缩放；若服务端在爆炸后不下发 S12 则看不到效果。与 `Velocity` 类模块同开会叠加。

## 2026-12-03 — 移植 BugUp（虚空上移核心）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `BugUp - Augustus` | Augustus | 摔落超过 `Max Fall Distance` 且下方为虚空（`Only Void`：往下 8 格无实心方块）时自救：`Teleport`（发位置包让服务端拉回最后落地点，200ms 节流）/ `SetPosition`（本地设回）/ `OnGround`（补发 onGround）。飞行/创造跳过。原版 Collision/AirStuck/NCP/AutoPlatform 依赖私有子系统（getCollidingBoundingBoxesCapped/SilentSlotManager/物理预测），未复刻（已记录） |

### 深度检查

- `BugUp` 记录最后一次落地坐标，仅在离地且超阈值触发；`Teleport` 200ms 节流避免刷包；`blockBelow` 扫描 Y 下界截断；3 个设置全有消费方。

### 校验

- 双栈注册 602/602，`module` 子树 PARITY_OK；`BugUpAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m43s）。
- jar 含 `BugUpAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5567，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证：`Teleport` 依赖服务端接受位置包并把玩家拉回，不同反作弊表现不同；`SetPosition` 会与服务端位置不同步，可能被拉回或触发校正。属 BugUp 本身的预期取舍。

## 2026-12-03 — 移植 BlockESP（通用按方块画框）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `BlockESP - Augustus` | Augustus | 通用方块 ESP（BedESP/ChestESP 的通用版）：`Blocks` 逗号分隔（数字 id 或注册名如 `bed`/`chest`/`mob_spawner`），按 `Range` 扫描已加载方块并画包围盒。`Color`、`Through Walls`（关深度测试）可调 |

### 深度检查（热路径）

- 扫描每 `Scan Delay` tick 一次并缓存到 `List<BlockPos>`，渲染只画缓存（最多 512 个），**不在渲染线程做方块扫描**，符合热路径红线。
- 扫描用 `BlockPos.MutableBlockPos.set` 复用对象、y 限玩家±16、命中上限 4096，避免大范围分配；换世界清缓存；`Blocks` 串变更才重解析 id 集合。5 个设置全部有消费方。

### 校验

- 双栈注册 601/601，`module` 子树 PARITY_OK；`BlockESPAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m35s）。
- jar 含 `BlockESPAugustus.class`。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5566，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证（无图形）：方块命中/画框坐标按 `drawBoundingBox` 世界坐标约定实现，需实机确认渲染位置与穿透表现；低配机若 `Range` 调大仍可能有扫描峰值，可调小 `Range`/加大 `Scan Delay`。

## 2026-12-03 — AutoRegister 对齐参考实现 + 默认模式审计

### 修复 / 对齐（`AutoRegister - Augustus`）

旧版只认聊天包里的 `/register`、单密码、收包即发。按 Augustus 参考补齐：
- 触发：聊天包(`c`) 与 **标题包 `S45PacketTitle`** 都识别；`/register`、`/reg `、`/login` 均触发。
- 密码模式：`Password Mode` = `Custom`（手填）/ `Generated`（`sha256(用户名)` 的 base64 前 12 位，与参考一致）。私有 `Private/Private2` 依赖客户端账号哈希，未复刻。
- 延迟：`Delay`（0..4000ms）后再发；Netty 收包只登记待发命令，真正 `sendChatMessage` 放主线程 `PreUpdate`（消除收包线程直接发聊天的隐患）。

### 深度检查（默认模式审计）

- 扫描全模块 `ModeValue.setDefault("X")`：针对仅用字面 `SubMode` 的模块比对默认名是否命中；父模块用自定义 `Mode` 子类（名字在类内）者按约定跳过。未发现真实默认模式错配（命中项均为自定义 Mode 类，非字面 SubMode）。

### 校验

- 双栈仍 600/600，`module` 子树 PARITY_OK；`AutoRegisterAugustus.java` 两栈一致。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m15s）。
- H3 define_ok=195 VERIFY_ERR=0；全 jar ok=5565，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- 未实机验证。`Generated` 密码与 Augustus 的 SHA-256+base64 前 12 位一致，可作为稳定可复现密码；标题包提示路径依赖服务端以 Title 下发注册/登录告示。

## 2026-12-03 — 移植 AutoLeave + 别名冲突审计

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `AutoLeave - Augustus` | Augustus | 低血/岩浆/水/死亡任一条件满足时自动断开服务器（`sendQuittingDisconnectingPacket`）。与 `AutoLog`（低血/附近玩家）互补，补上岩浆/水/死亡触发。原版 StaffDetector/AFK/按键离开未复刻（已记录）。`triggered` 防重复发包，重启用复位 |

### 深度检查（别名冲突审计）

- 对全部 599 个已注册模块解析 `@ModuleInfo.aliases()[0]`：**0 别名冲突、0 重复注册、599 个已注册类全部带 ModuleInfo**。GUI/命令按显示名解析不会出现二义。

### 校验

- 双栈注册 600/600，`module` 子树文件列表 PARITY_OK；`AutoLeaveAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m33s）。
- jar 含 `AutoLeaveAugustus.class`。
- H3 merged-bin：define_ok=195，VERIFY_ERR=0；H4/全 jar：ok=5565，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- AutoLeave 未实机验证：低血判定用 `getHealth`（含吸收金心前的血量口径），岩浆/水用 `isInLava/isInWater`；死亡触发在服务端判定前可能被复活覆盖，属可接受。全部条件默认关闭（死亡除外）。

## 2026-12-03 — 移植 TabGui（补上 Myau 最后一个缺口）

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `TabGui - Myau` | Myau | 游戏内左侧键盘导航标签菜单：↑/↓ 选分类，→/回车展开模块列表，展开后 ↑/↓ 选模块、回车开关、← 收起。按分类一次性构建模块缓存；绘制只画滚动窗口内最多 12 行，避免每帧遍历/绘制 500+ 模块。设置 `Background`。关闭时清空缓存 |

### 深度检查

- TabGui 自身：设置全部有消费方（`Background` 用于底板绘制）；`Localization.ce` 缺失 key 回退原名，不会 NPE；模块缓存仅在首次/重新启用时构建，热路径不每帧分配大对象。
- 至此对照 Myau 模块清单，除已被覆盖（`PotionEffects`≡`PotionHUD`）或补丁空壳（`ViewClip`）外，**Myau 模块已全部有对应实现**。

### 校验

- 双栈注册 599/599，`module` 子树文件列表 PARITY_OK；`TabGuiMyau.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m37s）。
- jar 含 `TabGuiMyau.class`。
- H3 merged-bin：define_ok=195，VERIFY_ERR=0；H4/全 jar：ok=5564，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- TabGui 未实机验证（无图形环境）：键盘导航、点击开关、滚动窗口的逻辑已编译通过，但视觉布局/坐标与真实按键响应需实机确认。方向键在游戏内默认无冲突，未 cancel 事件。

## 2026-12-03 — 移植 PerfectHit + 收包线程审计

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `PerfectHit - Augustus` | Augustus | 在上一击 `maxDelay` 窗口内、目标受击硬直（hurtTime<=1）将结束时按 `CPS` 补点击（`playerController.attackEntity`+`swingItem`）。没命中过就不自己起手（避免空放）；`Force` 无视硬直窗口直接补。命中时间同时取自 `AttackEvent` 与出站 `C02PacketUseEntity(ATTACK)`，覆盖普通左键与 KillAura |

### 深度 bug 检查（收包线程审计）

- 扫描全部含 `PacketReceiveEvent` 监听器的模块，定位“监听器内直写 `thePlayer.motion/pos/rotation` 且无 `MainThreadUtil`”的候选 23 个。
- 逐一核对：这些 motion/pos 写入实际都位于同文件的 `PreUpdateEvent`（主线程）回调中，收包回调只写 `volatile` 标志位——属**正确设计**，无 Netty 线程违规。出站 `PacketUtil.send`/`sendChatMessage` 在 Netty 上走线程安全的发送队列，也不构成违规。
- 结论：本轮未发现新的真实线程 bug（不虚报、不乱改）。

### 校验

- 双栈注册 598/598，`module` 子树文件列表 PARITY_OK；`PerfectHitAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（3m21s）。
- jar 含 `PerfectHitAugustus.class`。
- H3 merged-bin：define_ok=195，VERIFY_ERR=0；H4/全 jar：ok=5563，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- PerfectHit 未实机验证；与 KillAura/AutoClicker 同开会叠加点击（用户应按需只开其一）。`attackEntity` 走原版攻击管线（强化/暴击/包序由服务端校验），不会绕过反作弊校验。

## 2026-12-03 — 移植 FastStop + Forge 侧 dead-setting 复查

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `FastStop - Augustus` | Augustus | 松开移动键瞬间停住。地面/空中各一套模式：`None`/`Unlegit`（水平 motion 直接清零）/`Unlegit Edge`（刚停下仍带惯性时临时强制 SafeWalk 防掉边）；`Not While Flying` 开关。原版 `Legit` 模式依赖逐 tick 位置预演，需自建等价预测，暂未复刻（已在源码注释记录） |

### 深度 bug 检查（Forge 侧 dead-setting 复查）

- 对 Forge `module/impl` 全量扫描 2324 个 `Value` 声明，命中 31 个“仅声明无引用”候选，全部为 Value+子模式框架误报（`Disabler`/`AntiBot`/`ESP`/`SessionStats`），与 Nova 侧一致，**Forge 无独有真死设置**。
- 两栈声明的 Value 数量一致（2324），确认上轮 3 个死设置两栈均已清除。

### 校验

- 双栈注册 597/597，`module` 子树文件列表 PARITY_OK；`FastStopAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- jar 含 `FastStopAugustus.class`。
- H3 merged-bin：define_ok=195，VERIFY_ERR=0；H4/全 jar：ok=5562，VERIFY_ERR=0，LINK_ERR=34（外部平台 API）。

### 风险 / 未验证

- FastStop 三模式均未实机验证；`Unlegit` 清零 motion 可能被反作弊记录（这是 Unlegit 的设计取舍）。`SafeWalk` 用负距离 `-5.0` 强制开启（与 `Fences` 一致）。
- 无图形环境，未跑真实客户端。

## 2026-12-03 — 移植 SaveMoveKeys + 全量 dead-setting 扫描

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `Save Move Keys - Augustus` | Augustus | 打开 GUI 时缓存前/后/左/右/跳跃键的按下状态与 pressTime，关闭 GUI 后延迟 N tick 恢复；仅在物理键仍按住时恢复，换世界（S07）清空缓存。设置 `Restore Delay(0..5)` |

### 深度 bug 检查（dead-setting 全量扫描）

扫描 2326 个 `Value` 字段声明，命中 34 个“仅声明无引用”候选，逐一核对：
- **31 个误报**：属 Value+子模式框架（`Disabler`/`AntiBot` 的 `new BooleanValue(name,this,def,new XxxDisabler())`、`ESP`/`SessionStats` 的 `add(new SubMode/子实现)`），由 Value 框架消费选中子模块，非死设置。
- **3 个真死设置已删（两栈）**：`Debugger.timeSinceMove`、`CheatDetector.alertType`（移除后未用的 `ModeValue`/`SubMode` import 一并清理）、`Test.runIf`（移除未用 `StringValue` import）。

### 校验

- 双栈注册 596/596，`module` 子树文件列表 PARITY_OK；`SaveMoveKeysAugustus.java` 两栈一致（纯 Java 8 语法，直接 cp）。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（1m39s）。
- jar 含 `SaveMoveKeysAugustus.class`。
- H3 merged-bin：define_ok=195，VERIFY_ERR=0。
- H4/全 jar：ok=5561，VERIFY_ERR=0，LINK_ERR=34（均为 Bukkit/Bungee/Sponge/Nashorn/FML 外部 API，无 `com.alan`）。

### 风险 / 未验证

- SaveMoveKeys 依赖 `TickEvent` 在 GUI 打开期间仍每 tick 触发（多人下客户端世界持续 tick，满足）；若某环境 GUI 期间不 tick，则退化为不动作、不崩溃。未实机验证。
- 其余未实机验证（无图形环境）。

## 2026-12-03 — dead-setting 修复同步 Forge（补打包）

上一轮在 Nova 改了 7 个文件但漏了同步 Forge / 重打包，本轮把这 7 处语义补进 Forge 并重建 jar。

### 修复（两栈一致）

| 位置 | 根因 | 改法 |
|---|---|---|
| `VulcanChecksDisabler` | `zx` / `keepSprintToDisableKeepSprintSpoof19` 两个 BooleanValue 无消费方 | 两栈删除（Forge 仍有，Nova 已删） |
| `WatchdogVelocity` | `damageBoostNotForHypixel` / `damageBoostSpeed` 无消费方 | 两栈删除；顺带清掉未用的 `NumberValue` import |
| `VulcanVelocity` | `damageBoost` / `damageBoostSpeed` 无消费方 | 两栈删除；清掉未用 `NumberValue` import |
| `AntiKnockbackRavenB4` | Forge 的 `explosion` 判定丢了 `cancelExplosion.wo()`，爆炸包被无条件拦截（开关失效 + bug） | Forge 补回 `this.cancelExplosion.wo() &&`，与 Nova 对齐 |
| `WatchdogReduceVelocity` | Forge 缺 `cancelExplosions` 消费（S27 未拦截） | Forge 补 S27 拦截分支 + import，与 Nova 对齐 |
| `HurtCamera` | Forge 未乘 `intensity`（死设置） | Forge 补 `* this.intensity.wo().doubleValue()` |
| `NCPLongJump` | Forge 硬编码 `159.9F`，`bunnyFriction` 死设置 | Forge 改用 `this.bunnyFriction.wo().floatValue()` |

### 校验

- 双栈注册 595/595，`module` 子树文件列表 PARITY_OK。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL（3m19s）。
- jar 含上述 9 个 class（含 `AntiKnockbackRavenB4$HeldPacket`）。
- H3 merged-bin：define_ok=195，VERIFY_ERR=0。
- H4 全 jar：ok=5560，VERIFY_ERR=0，LINK_ERR=34（均为 Bukkit/Bungee/Sponge/Nashorn/FML 外部 API，无 `com.alan`）。

### 风险 / 未验证

- 均未实机验证（无图形环境）。
- Forge 侧 `AntiKnockbackRavenB4` 用 `HeldPacket` 静态类替代 Nova 的 record，属 Java 8 兼容回退，语义等价。

## 2026-12-03 — 双栈对齐 + Myau 移植

### 新增模块

| 模块 | 来源 | 说明 |
|---|---|---|
| `WTap - Myau` | Myau | 攻击后先等待 5.5 tick，再清零前进 1.5 tick 以重置疾跑；饥饿/撞墙/疾跑键条件与原版一致，攻击间隔 ≥500ms |
| `AutoBlockIn - Myau` | Myau | 选最硬方块、BFS 找可放置面、PreMotion 静默转头、对齐后右键，把自己围起来；带进度显示 |

### 修复

| 位置 | 根因 | 改法 |
|---|---|---|
| `BedNukerMyau` | 混淆包不存在 `Item.getDigSpeed(ItemStack,IBlockState)` | 改用 `ItemTool.getStrVsBlock(stack, block)`；`ItemPickaxe` → `ItemTool` |
| `WtapMyau` | 混淆 `GameSettings.keyBindSprint` 不存在 | 改用混淆名 `cgG` |

### 校验

- 双栈注册 595/595，`module` 子树 diff IDENTICAL。
- Nova `compileJava` BUILD SUCCESSFUL；Forge `bundleForgeJar` BUILD SUCCESSFUL。
- jar 含 `BedNukerMyau` / `WtapMyau` / `AutoBlockInMyau` 三个 class。
- JVM define/link 校验：VERIFY_ERR=0（外部平台依赖缺失不计）。

### 风险 / 未验证

- 三个新模块均未实机验证（无图形环境），尤其 AutoBlockIn 的 BFS 放置与静默转头时序。
- `AutoBlockIn` 移除了 Myau 的 item-spoof（依赖其私有 SwapItemEvent），改为直接切槽并在关闭时还原。

## 历史快照（B20.0 单栈，已过时）

| 项 | 值 |
|---|---|
| 版本 | B20.0 |
| 注册模块 | 517 |
| 构建 | 通过（`./gradlew clientJar --offline`） |
| 最近回归 | 2026-11-28，40 秒启动回归，0 SIGILL / 0 未捕获异常 / 0 [Event] 报错 |
| 打包 | `forge-jarmod-package/AxtroxxClient-B20.0.jar`（md5 `3afa534186c88f6237ffe83aef2dbb10`） |
| 下一轮建议 | 实机验证 B12.36 新增战斗变体与 B20.0 修复项；继续 Augustus / Slinky / RavenB4 |

> 每轮结束后更新本表；「只写事实，无法实机验证的写明「未验证」」。

## B20.0 — 版本进位 + 最终修复/打包

### 新增模块（B12.36 增量，已并入 B20.0）

| 模块 | 来源 | 说明 |
|---|---|---|
| `AutoJump - RavenB4` | RavenB4 | 脚下下一 tick 会踩空才按住跳跃；可禁止潜行触发 |
| `NoFall - RavenB4` | RavenB4 | Spoof / NoGround / Extra / Precision / Position 五模式 |
| `Criticals Custom - Augustus` | Augustus | Interval 节流 + 最多 4 个随机 YAdd C04/C06，逐包 onGround |
| `SilentMurder Packet - Augustus` | Augustus | 攻击前只发 C09 切武器，PostMotion 发回，不碰 currentItem |
| `Velocity Water - Augustus` | Augustus | 仅水中缩放自己的 S12 击退 |

### 修正（根因 + 改法）

| 位置 | 根因 | 改法 |
|---|---|---|
| `SilentMurderPacketAugustus` | `lastAttackTick = Integer.MIN_VALUE`，首次攻击 `ticksExisted - MIN_VALUE` 整型溢出成负数，被当成冷却中，第一次攻击永远不切武器 | 先判断 `lastAttackTick != MIN_VALUE` 再算冷却 |
| `NoFallRavenB4` | PacketSend 监听先调 `active()` 后判空，玩家未初始化时 NPE | 监听入口先判 `thePlayer` / `theWorld` |
| `NoFallRavenB4` | Extra 模式把 timer 设为 0.75，切模式/进创造/切世界后可能永久卡住 | PreUpdate 检测模式或 active 变化即恢复 1.0；新增 WorldChange 重置 |

### 版本与打包

- `Client.VERSION`、jar 文件名、版本 json、`install.command`、`安装说明.md`、CHANGELOG 六处统一为 **B20.0**。
- 旧 `AxtroxxClient-B12.35.jar` 已移出发布目录到 `build/archive/`。
- 发布包仍是**版本注入**，不是 `mods/` 模组：jar 内含补丁版 `net.minecraft.*`，必须早于原版加载；且为 Java 21 字节码，1.8.9 Forge 的 Java 8 环境读不了。要支持 `mods/` 只能整体重写成 Forge coremod/ASM，违反“不重写”约束，不做假包。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 517 / 517，0 重复注册 |
| 别名审计 | 436 个，0 冲突 |
| 重复 import | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（8 个既有弃用警告） |
| 启动回归 | 40 秒无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理 / shader 噪声 |
| 安装包 | `AxtroxxClient-B20.0.jar`，md5 `3afa534186c88f6237ffe83aef2dbb10`，jar 内存在 `VERSION=B20.0` |

### 风险（含未验证项）

- B12.36 五个新模块与 B20.0 三处修复均**未实机验证**，只能确认编译和主菜单启动。
- `mods/` 文件夹、Forge 真实启动链、Android Pojav 均未验证；按当前架构不可行/未测。
- Java 21 为硬要求。

## B12.35 — 性能优化轮

### 优化

| 位置 | 改动 |
|---|---|
| `TargetComponent` | 新增距离版过滤：`f/a` 在遍历时一次算完距离，不再先建全量 list 再二次过滤；公共筛选抽成 `matches` |
| `AimAssist - LeaderClient` | 世界内玩家 ≤1 时直接返回，跳过准星射线与候选遍历 |
| `TargetStrafe - LeaderClient` | 最近点比较改用平方距离，去掉每 tick 的 sqrt |

### 说明

- 行为不变，只减少列表分配、射线和开方；TargetComponent 仍保持原筛选条件与顺序。
- 继续只按仓库内 Augustus / Slinky / RavenB4 源码补模块（本轮未新增模块）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 512 / 512，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.35.jar`，md5 `1a41d7bdd7f10c5ce692d33c57ae748a`，jar 内 `VERSION=B12.35`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.34 jar 已移出包目录 |

### 风险（含未验证项）

- 性能改动未实机测帧；TargetComponent 距离版只用于 KillAura 目标路径，ESP 渲染缓存路径未改。
- 后续仍只按仓库内 Augustus / Slinky / RavenB4 源码补模块。

## B12.34 — 性能优化轮

### 优化

| 位置 | 改动 |
|---|---|
| `TargetComponent` | 全量目标过滤从 stream 改成单次 for 循环；渲染缓存从 `HashMap<Long>` 改成 64 槽数组，去掉 Long 装箱与 HashMap 查找 |
| `TargetComponent.f/a/e` | 距离过滤从 stream 改成复用容量 list 的 for 循环 |
| `TargetStrafe - LeaderClient` | 3–24 点的 sin/cos 预计算表，PreUpdate 与 Render3D 不再每 tick/每帧调用三角函数 |
| `Saver - Augustus` | 每 tick 记录从 new JsonObject 改成 float[40000] 原始数组，关闭时才构建 JSON，避免 2 万对象常驻 |
| `KillAura Switch - RavenB4` / `KillAura Multi - Augustus` | 目标数 ≤1 时跳过排序 |

### 说明

- 行为保持不变，只改数据结构和热点路径；没有改渲染结果或目标筛选条件。
- TargetComponent 是 ESP/Nametags/Tracers/KillAura 公共路径，改动影响面最大，已通过编译与启动回归。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 512 / 512，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.34.jar`，md5 `dbc4032a4e0cb41a9926e7b263572af9`，jar 内 `VERSION=B12.34`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.33 jar 已移出包目录 |

### 风险（含未验证项）

- 性能改动只做静态分析与启动回归，未实机测帧；TargetComponent 过滤顺序已人工核对但仍需游戏内确认 ESP/Nametags 数量一致。
- Saver 现在关闭时才构建 JSON，内存占用降低但关闭瞬间会有一次构建开销。
- 后续仍只按仓库内 Augustus / Slinky / RavenB4 源码补模块。

## B12.33 — Augustus / Slinky / RavenB4 战斗第二十批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `Velocity Jump - Slinky` | Combat | 仅 Jump：受击后地面疾跑跳一下，下一 tick 还原跳跃键 |
| `Velocity Hit - Slinky` | Combat | 仅 Hit：命中后水平 motion 保留 60%，可 Every hit |
| `Velocity Push - Augustus` | Combat | 仅 Push：S12 缩放后沿视线额外加水平推力 |
| `Velocity Custom - Augustus` | Combat | 仅 Custom：自定义 H/V 百分比缩放 S12 |
| `AutoLadder - RavenB4` | Combat | 下落时在已有实体墙面放梯子；不含源垫脚方块/路径逻辑 |

### 说明

- 只加仓库内 Augustus / Slinky / RavenB4 源码，命名 `模块 - 客户端`。
- AutoLadder 是简化版：只贴现有墙放梯子，不会先搭垫脚方块，也没有多段路径。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 512 / 512，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.33.jar`，md5 `e4f48330dcbc9608c84d745e48f718e2`，jar 内 `VERSION=B12.33`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.32 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。Velocity Hit/Jump 直接改 motion/跳跃输入，可能与服务器校验冲突。
- AutoLadder 只适用于旁边已有实体墙的场景，开阔坠落无法救；放梯子后立即还原槽位。
- 后续仍只按仓库内 Augustus / Slinky / RavenB4 源码补模块。

## B12.32 — 查修轮

### 修复

| 模块 | 问题 | 改法 |
|---|---|---|
| `NoRotate - RavenB4` | 收包时先取消 S08，但主线程任务会因模块中途关闭而放弃应用，导致服务端位置丢失 | apply 只判空 player/world，不再检查 enabled |
| `AutoGapple - Augustus` | 切世界保留旧槽位/吃苹果状态，可能在新世界还原错误槽 | WorldChange 重置 previousSlot/eatingTicks 并还原使用键 |
| `AutoSoup - Augustus` | 切世界保留 stage/汤槽，可能在新世界继续旧流程 | WorldChange 重置全部状态并还原使用键，不碰新世界背包 |
| `AutoArmor - Augustus` | 切世界保留 openedInventory，可能误关新界面 | WorldChange 清 openedInventory/lastEquip |
| `Criticals Packet - Augustus` | 攻击事件已被其它模块取消时仍会发包 | AttackEvent 先判 isCancelled |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 507 / 507，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.32.jar`，md5 `5b0499ab9b7ef89cbf23b0fb812bb0f8`，jar 内 `VERSION=B12.32`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.31 jar 已移出包目录 |

### 风险（含未验证项）

- 全部修复未实机验证；NoRotate 仍取消 S08，主线程应用时序需要实机确认。
- 后续仍只按仓库内 Augustus / Slinky / RavenB4 源码补模块。

## B12.31 — Augustus / Slinky 战斗第十九批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `AntiFireBall NoRotate - Augustus` | Combat | 仅 NoRotate：不转视角，范围/可见性满足时直接打火球 |
| `Velocity Reverse - Augustus` | Combat | 仅 Reverse：S12 水平取反，垂直按比例缩放 |
| `GommeMode New - Augustus` | Combat | 仅 New：/language 后不取消 45 槽窗口，等容器切换后关屏 |
| `Velocity Reduce - Slinky` | Combat | 仅 Reduce：正面受击按 Delay/Amount/FOV 缩放水平 motion |
| `Velocity Delayed - Slinky` | Combat | 仅 Delayed：受击恢复上一 tick motion，KeepVertical 三档 |

### 说明

- 只加仓库内 Augustus / Slinky 源码，命名 `模块 - 客户端`。
- 继续拆分已有合体模块，独立开关；Velocity 两个 Slinky 变体与四模式合体版并存。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 507 / 507，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.31.jar`，md5 `42204e60eeadca91d9d2384e65d0e0f6`，jar 内 `VERSION=B12.31`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.30 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。Velocity Reduce/Delayed 直接改 motion，可能与服务器位置校验冲突。
- GommeMode New 不取消窗口包，依赖 openContainer 切换，服务端行为可能不同。
- 后续仍只按仓库内 Augustus / Slinky / RavenB4 源码补模块。

## B12.30 — Augustus / Slinky / RavenB4 战斗第十八批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `Criticals Packet - Augustus` | Combat | 仅 Packet 模式：攻击补 6e-15 位置包 + C03(false) |
| `Velocity Spoof - Augustus` | Combat | 仅 Spoof 模式：取消 S12，主线程按缩放值应用 motion |
| `GommeMode Old - Augustus` | Combat | 仅 Old 模式：/language + 45 槽窗口取消关闭 |
| `NoRotate - RavenB4` | Combat | S08 按 Flags 应用位置/旋转，补 C06 并取消原包；位置写回主线程 |
| `Hitboxes Weapon - Slinky` | Combat | 仅持剑/斧时扩张命中盒重算 objectMouseOver |

### 说明

- 只加仓库内 Augustus / RavenB4 / Slinky 源码，命名 `模块 - 客户端`。
- NoRotate 的玩家位置/发包全部经 MainThreadUtil，符合收包线程红线；pitch==0 按源逻辑放行。
- Hitboxes Weapon 与 Hitboxes - Slinky、RavenB4 Hitbox 并存，差异是武器条件。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 502 / 502，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.30.jar`，md5 `0e3b5721c3c07ae0d8c458e5124d2f4e`，jar 内 `VERSION=B12.30`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.29 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。NoRotate 取消 S08 后可能导致与服务端位置/视角不同步；Velocity Spoof 直接改 motion 未验证。
- GommeMode Old 依赖 /language 与 45 槽窗口，仅特定服务器有效。
- Hitboxes Weapon 与其它准星模块同时开会争抢 objectMouseOver。
- 后续仍只按仓库内 Augustus / Slinky / RavenB4 源码补模块。

## B12.29 — Augustus / RavenB4 战斗第十七批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `BowAimbot Old - Augustus` | Combat | 仅 Old 公式：距离/1.75 预测 + 距离*0.11 俯角，满蓄力松弓 |
| `AntiFireBall Rotate - Augustus` | Combat | 仅旋转模式：转向接近火球，准星锁定后按 Delay 攻击 |
| `SilentMurder Timer - Augustus` | Combat | 仅 Timer 模式：C09 切 Murder 武器，elapsedTicks 补 1 并下一 tick 扣回 |
| `FastMine - RavenB4` | Combat | 压低 blockHitDelay + 改 curBlockDamageMP，PRE/POST/INCREMENT 视觉 |
| `DelayRemover - RavenB4` | Combat | leftClickCounter 清零 + jumpTicks 压到 3，直接字段无反射 |

### 说明

- 只加仓库内 Augustus / RavenB4 源码，命名 `模块 - 客户端`。
- SilentMurder Timer 复用 `SilentMurderAugustus.WEAPONS` 列表，避免复制武器表。
- FastMine INCREMENT 没有源 BlockUtils.breakSpeed，改为固定增量近似。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 497 / 497，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.29.jar`，md5 `1b64c25451647c2d22c7b10334ec1d10`，jar 内 `VERSION=B12.29`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.28 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。FastMine 直接改挖掘进度可能与服务器校验冲突；SilentMurder Timer 平衡扣回未验证。
- BowAimbot Old 是经验公式，远距离/移动目标可能偏。
- FastMine INCREMENT 是近似，不是源逐 tick 真实挖掘速度。
- 后续仍只按仓库内 Augustus / Slinky / RavenB4 源码补模块。

## B12.28 — 深度查修 + 性能优化轮

### 性能优化

| 位置 | 改动 |
|---|---|
| `AimAssist - LeaderClient` | 去掉每 tick ArrayList；准星射线每 tick 只做一次（原来每个候选各做一次）；距离只算一次 |
| `AimAssist - Slinky` | `valid` 改为 `targetDistance`，每候选只算一次包围盒距离与 FOV |
| `KillAura Switch - RavenB4` / `KillAura Multi - Augustus` | 目标列表改为复用 buffer，不再每 tick new ArrayList |
| `Hitbox - RavenB4` | 渲染跳过 64 格以外实体，减少每帧 AABB 构造 |
| `AutoBlockin - RavenB4` | 去掉每 tick `BlockPos[26]` 候选数组，改为逐个尝试 |

### 查修

| 模块 | 问题 | 改法 |
|---|---|---|
| `AutoBlock - RavenB4` / `AutoBlock Lag - RavenB4` / `AutoBlock Lag - Slinky` / `AutoBlock Combat - Slinky` / `KillAura Block - RavenB4` | 格挡期间只在开始按一次右键，键被其他模块重置后会停止格挡 | 格挡分支每 tick 重新置为按下，只在首次触发 onTick |
| 同上 | 世界切换时若仍在格挡，键状态可能遗留 | 由 PreUpdate 条件失效释放；本轮保证每 tick 状态收敛 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 492 / 492，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.28.jar`，md5 `bc4bcf9d827e62890ce709c9a6a568c2`，jar 内 `VERSION=B12.28`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致（B12.27 为内部中间构建，未单独出包，B12.28 统一同步） |

### 风险（含未验证项）

- 性能改动只做静态分析，未实机测帧；`KillAura` buffer 复用在递归/重入场景下未验证。
- 格挡每 tick 重置按键会与其它按键模块争抢右键，需实机确认。
- 后续仍只按仓库内 Augustus / Slinky / RavenB4 源码补模块。

## B12.27 — 战斗模块第二轮查修

### 修复

| 模块 | 问题 | 改法 |
|---|---|---|
| `AntiKnockback - RavenB4` / `KnockbackDelay - Slinky` / `KnockbackDelay Air - Slinky` | 切世界只清队列，holding/deadline 未重置，新世界收包可能继续被取消 | WorldChange 同时重置 holding 与 deadline |
| `TimerRange - Slinky` / `TimerRange Freeze - Slinky` / `TimerRange Burst - Slinky` | 窗口最小化/帧停时 Render2D 不回调，timer 可能永久为 0 | 增加绝对时间 fallback，PreUpdate 到点强制 endFreeze |
| `AutoSoup - Augustus` | 看到使用后如果汤未消失就可能进入完成分支 | 只有汤被消耗（手持不再是蘑菇汤）或再等 60 tick 才完成 |
| `Criticals NoGround - Augustus` | 攻击后若没有 C03，pending 会一直保留，污染后续移动包 | 500ms 超时清除 pending |
| `FastPlace - RavenB4` | 条件不满足时也把 rightClickDelayTimer 重置为 4，干扰其它放置/使用 | 只在曾经改过计时器时恢复 |

### 审计

编译、492 注册/0 重复、40 秒启动回归通过；B12.27 为中间构建，jar 已由 B12.28 取代。

## B12.26 — 战斗模块查修轮

### 修复

| 模块 | 问题 | 改法 |
|---|---|---|
| `KillAura Single - Augustus` | 玩家/怪物/动物开关关闭时，村民/铁傀儡等其它 LivingBase 仍会被选为目标 | 只允许玩家、EntityMob、EntityAnimal 三类 |
| `AutoSoup - Augustus` | 按下使用后 `isUsingItem` 仍为 false 时可能立刻进入“喝完”分支，汤没喝就丢碗/还原 | 增加 sawUsing/usingWait，确认进入使用状态或等待 10 tick |
| `Criticals Lag - Augustus` | ForceLag 默认开启时只要附近有目标就持续扣 C03，可无限冻结 | 只在最近攻击后 10 tick 且每次攻击仅触发一次延迟窗口 |
| `BackTrack - Slinky` / `BackTrack Target - Slinky` | 用 `getLastAttackerTime()` 当“上次攻击”判断，语义错误 | 改为 AttackEvent 记录 lastAttackTick |
| `HitSelect - Slinky` | 非 ServerTime 分支同样误用 `getLastAttackerTime()` | 改为 AttackEvent lastAttackTick |
| `KnockbackDisplace Combat - Slinky` | RequireFacingAway 设置未生效 | 增加目标是否背对玩家的判定 |
| `BackTrack - Slinky` / `BackTrack Target - Slinky` | 目标失效后回溯位置框残留 | 停止回溯时清 haveSnapshot |
| `TimerRange - Slinky` / `TimerRange Freeze - Slinky` | 冻结结束强制松开右键，会覆盖玩家手动按住 | 按物理按键状态还原 |
| `JumpReset - RavenB4` | S27 爆炸标志在 Netty/主线程之间可能被过早清零 | 改为爆炸时间戳 100ms 窗口判断 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 492 / 492，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.26.jar`，md5 `e5e5b71650f40f4478abcda60a7c3592`，jar 内 `VERSION=B12.26`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.25 jar 已移出包目录 |

### 风险（含未验证项）

- 本轮全部是静态修复，未实机验证；AutoSoup/Criticals Lag/BackTrack 的状态机需要游戏内确认。
- Criticals Lag 现在要求先有 AttackEvent；若攻击由纯发包模块发出，可能不触发。
- 后续仍只按仓库内 Augustus / Slinky / RavenB4 源码补模块。

## B12.25 — Augustus / RavenB4 / Slinky 战斗第十六批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `KillAura Packet - Augustus` | Combat | AttackMode=Packet：直接发 C02 + 挥手，不调用 playerController.attackEntity |
| `KillAura Block - RavenB4` | Combat | BlockRange 内持剑格挡，进入 AttackRange 松开攻击后继续格挡 |
| `GhostHand - RavenB4` | Combat | 准星指向实体时改为指向其身后方块，支持挖掘/放置/武器/工具/潜行/Bot 过滤 |
| `SafeWalk - RavenB4` | Combat | EDGE 模式：motion 预判踩空时自动按潜行，支持俯角/右键/方块/前进过滤 |
| `BackTrack Target - Slinky` | Combat | 只延迟目标 S14 移动包，其它世界包放行；回位/失效/到期冲队列 |

### 说明

- 只加 Augustus / Slinky / RavenB4，命名 `模块 - 客户端`。
- KillAura Packet 与现有 KillAura 变体独立；KillAura Block 合并 RavenB4 的格挡攻击循环。
- BackTrack Target 是整批收包版 `BackTrack - Slinky` 的目标级变体，副作用更小。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 492 / 492，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.25.jar`，md5 `31dde4f2fef8b64c6f91212d4196c3a9`，jar 内 `VERSION=B12.25`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.24 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。Packet KillAura 与其它攻击模块事件不互通、格挡攻击右键状态、GhostHand 覆盖准星、SafeWalk 边缘预判、BackTrack 目标包延迟。
- KillAura Block 每 tick 按住右键，可能与 AutoBlock 类模块互抢。
- GhostHand 会持续覆盖 objectMouseOver，和 Reach/Hitboxes/Piercing 冲突。
- SafeWalk 只按 motion 预判，不模拟输入加速度，斜向边缘可能漏判。
- 后续仍只按 Augustus / Slinky / RavenB4 范围补模块。

## B12.24 — Augustus / RavenB4 / Slinky 战斗第十五批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `KillAura Multi - Augustus` | Combat | 同一 tick 对最多 MaxTargets 个目标依次攻击，Head/Torso/Nearest 瞄准 |
| `AutoArmor Hotbar - Augustus` | Combat | 只扫描快捷栏护甲并 shift-click 装备 |
| `FastPlace - RavenB4` | Combat | 按住右键时压低 rightClickDelayTimer，支持最小按住/俯角/梯子过滤 |
| `AutoPlace - RavenB4` | Combat | 准星指向方块侧面时按 Frame/MinPlace 自动放置，避免重复/交互方块 |
| `KnockbackDelay Air - Slinky` | Combat | 仅空中从任意收包开始整批暂存 MaxDelay ms |

### 说明

- 只加 Augustus / Slinky / RavenB4，命名 `模块 - 客户端`。
- KillAura Multi 是 Augustus Multi 攻击模式的独立拆分；AutoArmor Hotbar 是 Hotbar 模式拆分。
- FastPlace/AutoPlace 使用本 jar 的 rightClickDelayTimer/onPlayerRightClick，无反射。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 487 / 487，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.24.jar`，md5 `3e9daa665fa1fcf63eb9774d20e157a8`，jar 内 `VERSION=B12.24`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.23 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。多目标连打可能被反作弊/服务器限速；FastPlace/AutoPlace 可能触发放置检查。
- AutoPlace 与 Scaffold/FastPlace 同时开会抢右键与放置位置。
- KnockbackDelay Air 整批暂存收包，与 Blink/FakeLag 叠加风险高。
- 后续仍只按 Augustus / Slinky / RavenB4 范围补模块。

## B12.23 — Augustus / RavenB4 / Slinky 战斗第十四批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `SprintReset Sneak - Slinky` | Combat | Sneak 模式独立：命中后按住潜行 Duration tick |
| `SprintReset Sprint - Slinky` | Combat | Sprint 模式独立：命中后松疾跑键并停疾跑 Duration tick |
| `TimerRange Freeze - Slinky` | Combat | Freeze then burst：先补 tick 攻击，再冻结恢复 |
| `TimerRange Burst - Slinky` | Combat | Burst then freeze：先冻结扣包，结束后补 tick 攻击 |
| `AutoBlock Lag - RavenB4` | Combat | 真实格挡后按概率扣住后续发包 LagDuration |

### 说明

- 只加 Augustus / Slinky / RavenB4，命名 `模块 - 客户端`。
- Slinky SprintReset 三模式合体版保留；本轮把 Sneak/Sprint 拆为独立变体。
- TimerRange 两模式拆为独立模块；RavenB4 AutoBlock 新增扣包分支，与无扣包版独立。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 482 / 482，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.23.jar`，md5 `c52a7194c8f9487c55afdd3ff591badf`，jar 内 `VERSION=B12.23`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.22 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。Sneak/Sprint 按键恢复、TimerRange 冻结/补 tick、AutoBlock 扣包队列。
- TimerRange Burst 扣包期间会暂存所有发包，与 Blink/FakeLag 叠加风险高。
- SprintReset Sneak 长按潜行可能影响移动/搭桥；Sprint 恢复时会强制 setSprinting(true)。
- AutoBlock Lag - RavenB4 与 AutoBlock - RavenB4 同开会抢右键状态。
- 后续仍只按 Augustus / Slinky / RavenB4 范围补模块。

## B12.22 — Augustus / RavenB4 / Slinky 战斗第十三批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `Criticals NoGround - Augustus` | Combat | NoGround-only：改 onGround+Floating，OnlyOnHit/跳跃/KillAura/地面空中过滤 |
| `Criticals Lag - Augustus` | Combat | Lag-only：目标受伤或 Force Lag 时扣 C03 到 LagDuration |
| `BowAimbot New - Augustus` | Combat | 仅 New 抛物线采样 + Predict Size，满蓄力自动松弓 |
| `AutoBlock Fake - RavenB4` | Combat | 只改 itemInUseCount 的假格挡动画，不按右键/不扣包 |
| `AutoBlock Lag - Slinky` | Combat | 真实格挡后按概率扣发包 LagDuration tick，不含假动画 |

### 说明

- 继续只加 Augustus / Slinky / RavenB4；命名统一 `模块 - 客户端`。
- Criticals NoGround/Lag 与已有 `Criticals - Augustus` 三模式合体版独立；BowAimbot New 与 Old/New 合体版独立。
- AutoBlock Fake（RavenB4）与 AutoBlock Lag（Slinky）分别拆出假动画和扣包两个维度。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 477 / 477，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.22.jar`，md5 `2c1fe08aa4fae4c16bcba6172e880a92`，jar 内 `VERSION=B12.22`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.21 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。Criticals 扣包与 Blink/FakeLag 叠加、BowAimbot 弹道、假 itemInUseCount、AutoBlock 按键/扣包时序。
- AutoBlock Fake 可能与真实格挡/使用物品状态互相覆盖。
- Criticals Lag 在目标持续 hurtTime>2 时会不断重置延迟窗口。
- “所有客户端每个战斗模块 1:1”仍未完成；后续仅按 Augustus / Slinky / RavenB4 范围补。

## B12.21 — Augustus / RavenB4 / Slinky 战斗第十二批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `KillAura Single - Augustus` | Combat | 单目标最近优先、Reaction Time 延迟、Head/BestHitVec/Nearest 瞄准、随机 APS |
| `KillAura Switch - RavenB4` | Combat | 多目标排序 + SwitchDelay 轮换，Silent/Lock/None 旋转 |
| `KillAura Legit - RavenB4` | Combat | 只缓慢转真实视角，转到 ≤5° 才攻击，不做 silent |
| `HitSelect Trade - Slinky` | Combat | Trade 分支：等待/受击延长/取消率/假挥手 |
| `HitSelect Crit - Slinky` | Combat | Crit 分支：下落暴击保留、上升取消、2–8 tick 窗口 |

### 范围与命名

- 仅 Augustus / Slinky / RavenB4；命名统一 `模块 - 客户端`。
- 本轮按用户示例增加多个 KillAura 变体，互不替换、独立注册。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 472 / 472，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.21.jar`，md5 `63a55cdcad9f903cf6c9b0d30a53d016`，jar 内 `VERSION=B12.21`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.20 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。多个 KillAura 同时开启会重复攻击/旋转；HitSelect Trade/Crit 与主 HitSelect 叠加会双重取消。
- KillAura Single/Legit 的 Reaction/慢速旋转参数未实机调过，手感未知。
- KillAura Switch 的轮换在主目标死亡/离开范围时可能短暂锁到列表旧索引。
- 后续仍只按 Augustus / Slinky / RavenB4 范围补模块。

## B12.20 — Augustus / RavenB4 / Slinky 战斗第十一批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `ReverseAutoArmor - Augustus` | Combat | 打开背包后逐个脱下 5–8 护甲槽（shift-click/Drop），可自动开背包 |
| `AutoSwap - RavenB4` | Combat | 手持方块低于 SwitchAt 时切到同 item/任意方块中数量最多的 hotbar 槽 |
| `InvManager - RavenB4` | Combat | 背包打开时自动换更好护甲、最佳剑换 1 号槽、丢弃垃圾物品 |
| `Criticals Packet - Slinky` | Combat | 仅 packet 模式：下落且近期攻击时扣 C03，按每包预算到期原序放行 |
| `Criticals Timer - Slinky` | Combat | 仅 timer 模式：下落锁实体时降 timerSpeed，PostMotion 补 boost |

### 范围修正

- 用户明确：只加 Augustus / Slinky / RavenB4，别移植其他客户端的无用模块；本轮 5 个全部来自这三家。
- Criticals Packet/Timer 是把已有 `Criticals - Slinky` 的双模式拆成独立变体，方便单独开关。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 467 / 467，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.20.jar`，md5 `54f203e61efea6abfd407e8c16d1bc28`，jar 内 `VERSION=B12.20`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.19 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。卸甲/换甲容器交互、AutoSwap 槽位争抢、InvManager 清垃圾误删、Criticals 扣包/补 tick。
- InvManager 的“垃圾”判定是白名单近似，可能误删特殊物品；使用前先检查。
- AutoSwap 使用真实 currentItem，会与 AutoTool/AutoWeapon 切槽冲突。
- Criticals Packet 与 Blink/FakeLag/BackTrack 叠加会延长扣包队列。
- “所有客户端每个战斗模块 1:1”仍未完成；后续仅按用户范围补 Augustus / Slinky / RavenB4。

## B12.19 — Augustus / RavenB4 / Slinky 战斗第十批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `AntiFireBall - Augustus` | Combat | 接近中的火球自动拦截；NoRotate 直接打/旋转后打，PreAim/Range/Delay/Ticks 过滤 |
| `AutoArmor - Augustus` | Combat | 按护甲值+保护附魔选最佳盔甲，Basic 直接 shift-click/OpenInv 开背包 |
| `AntiFireball - RavenB4` | Combat | 记录远处大型火球，范围内/FOV 内每 2 tick 标记、下一 tick 攻击；飞行/Scaffold/手持物过滤 |
| `AutoTool - RavenB4` | Combat | 准星停留后按 getStrVsBlock 选最快工具，支持鼠标/右键/潜行/交互方块过滤与还原 |
| `HitSelect Air - Slinky` | Combat | 专门取消空点，Cancel rate air/假挥手/武器/疾跑过滤 |

### 实现说明

- Augustus AutoArmor 只实现 Basic/OpenInv；SpoofInv/Hotbar/GommeQSG/可视化未复刻。
- Raven AntiFireball 用 PreUpdate 扫描新增大型火球，替代源 EntityJoinWorldEvent；只记录距离平方>20 的新火球。
- Raven AutoTool 的“最佳工具”直接用 ItemTool.getStrVsBlock，不依赖源 ItemUtils 的材料映射。
- HitSelect Air 是 Slinky HitSelect 的空点分支独立变体，不含 Trade/Crit 逻辑。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 462 / 462，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.19.jar`，md5 `20569aa18a436529010e830bf66bb63c`，jar 内 `VERSION=B12.19`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.18 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。火球轨迹/接近判定、AutoArmor shift-click 时序、AutoTool 工具速度、空点取消与 KillAura 事件顺序。
- AntiFireballRavenB4 只记录大型火球，普通 EntityFireball 不拦截；与 Augustus AntiFireBall 行为不同。
- AutoArmor OpenInv 会真实打开/关闭背包，可能与其他容器模块冲突。
- AutoTool 切换真实槽位，可能与 AutoWeapon/SilentMurder 争抢。
- HitSelect Air 可能取消 KillAura 的空攻击包，需实机观察是否影响连击。
- “所有客户端每个战斗模块 1:1”仍未完成。

## B12.18 — Augustus / RavenB4 / Slinky 战斗第九批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `Saver - Augustus` | Combat | 每 tick 记录 yaw/pitch，关闭时写 `run/Axtroxx/saver-时间戳.json`，上限 20000 条 |
| `Teams - Augustus` | Combat | Name/Color/Clan 队伍识别，AutoTeams/多队逻辑；接入 TargetComponent 过滤 |
| `AutoBlockin - RavenB4` | Combat | 六方向简化自我包块：找可替换+支撑位置、切方块、瞄准支撑面放置 |
| `Reach Combat - Slinky` | Combat | 攻击后 9 tick 冷却，冷却低于 ActivateTime 才扩 objectMouseOver 到 Distance |
| `KnockbackDisplace Combat - Slinky` | Combat | 取消首刀、偏转 yaw/pitch 一 tick、还原并补刀；C03 暂存、方向/附魔/疾跑条件 |

### 实现说明

- AutoBlockin 源的 A* 寻路、百分比 HUD、完整朝向缓存未复刻，只做自身六方向支撑放置。
- Teams 的 Color/Name/Clan 判定接入 TargetComponent；AutoTeams 关闭且仅一队时不过滤。
- Reach Combat 用 objectMouseOver 重选近似引擎 reach query；ghost 分类的 ReachSlinky 保持不变。
- KnockbackDisplace Combat 与已有 KnockbackDisplaceSlinky、RavenB4 Displace 并存，差异是“取消首刀→下一 tick 补刀”的时序。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 457 / 457，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.18.jar`，md5 `c001aa699edd030089d9b099af2e83a0`，jar 内 `VERSION=B12.18`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.17 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。Saver 落盘、Teams 误判、AutoBlockin 放置支撑/卡窒息、Reach 冷却时序、Displace 补刀命中。
- AutoBlockin 会真实消耗并放置方块，可能把自己卡死；复杂地形没有 A* 路径。
- Teams Clan 解析依赖特定 `§7 [§e` 显示名格式，其他服务器可能失效。
- Reach Combat 与 Hitboxes/Piercing/其他 Reach 同时开启会争抢 objectMouseOver。
- KnockbackDisplace Combat 取消首刀后依赖下一 tick 目标仍存在/在范围内。
- “所有客户端每个战斗模块 1:1”仍未完成。

## B12.17 — Augustus / RavenB4 / Slinky 战斗第八批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `GommeMode2 - Augustus` | Combat | 持剑延迟后右键+/language 或 NewNew 背包序列；监听 45 槽窗口关闭/取消，New 恢复移动键 |
| `KillAura Range - Augustus` | Combat | Min/Max 范围迟滞、FOV yaw/pitch、hitbox 百分比、随机 APS、Silent/Lock/None |
| `InventoryClicker - RavenB4` | Combat | 背包/箱子按住左键+Shift，按 Inventory CPS 直接 shift-click 当前槽位 |
| `Velocity Combat - Slinky` | Combat | Reduce/Jump/Hit/Delayed 四模式，击退包/爆炸/回位标志，移动/武器/鼠标/目标过滤 |
| `Weapons - Slinky` | Combat | 9 槽开关、剑/斧/锋利/击退/火焰附加/空手判定；接入 AutoWeapon - Slinky |

### 重要修正

- 已有未跟踪模块 `KillAuraAugustus.java` 在本轮被新实现误覆盖；已从覆盖前仍留在 `build/classes` 的旧 class 用 CFR 反编译恢复源码，并移除反编译头/修正 NumberValue 参数。原模块行为、类名、别名、注册均保留。
- 新写的范围迟滞实现改为独立 `KillAuraRangeAugustus` / `KillAura Range - Augustus`，没有替换原模块。

### 实现说明

- Augustus KillAura Range 是核心简化版；原 `KillAura - Augustus` 仍是继承 KillAuraBase 的 AimSpeed/反应时间/随机化版本。
- GommeMode2 是服务器特定语言窗口流程，不是通用增益。
- Slinky Velocity Combat 的随机 walk 概率简化为均匀随机；Reduce 的 FOV 用水平 motion 与视线夹角。
- Weapons 自定义物品 ID 列表未复刻；AutoWeapon 在 Weapons 未启用时仍回退到剑/斧规则。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 452 / 452，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.17.jar`，md5 `382fec5410416b31921990c180e7d7e7`，jar 内 `VERSION=B12.17`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.16 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。GommeMode2 服务器窗口时序、KillAura Range 范围迟滞、InventoryClicker GUI 坐标、Velocity 四模式、Weapons 附魔判定。
- 原 KillAuraAugustus 源码由 class 反编译恢复， formatting/反编译痕迹可能与原手写源不同，但字节码行为已通过编译与启动回归；后续修改前先读该文件。
- Velocity Combat 的 Hit 模式在 PostMotion 缩放 motion，未验证与 KillAura 攻击事件的精确先后。
- Weapons 启用后 AutoWeapon 会按槽位/附魔规则选武器，可能不再是“第一把剑”。
- “所有客户端每个战斗模块 1:1”仍未完成。

## B12.16 — Augustus / RavenB4 / Slinky 战斗第七批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `AutoGapple - Augustus` | Combat | 随机低血量阈值吃金苹果，真实切槽+右键吃完还原；目标血量/KillAura/再生吸收过滤、后跳吃 |
| `AutoSoup - Augustus` | Combat | 随机低血量阈值选汤、延迟切槽/点击、吃完丢碗还原；随机槽/延迟/停止攻击 |
| `Velocity - RavenB4` | Combat | 受击当 tick 按概率缩放水平/垂直 motion；目标/按 S/AntiKnockback 过滤 |
| `KillAura - RavenB4` | Combat | APS/距离/FOV/排序/玩家怪物开关；Silent/Lock view/None 旋转，独立战斗循环 |
| `AutoBlock Combat - Slinky` | Combat | 格挡 MaxHoldTime 后松手扣包，LagChance/Duration、假 itemInUseCount、攻击冲包/立即重格挡 |
| `AutoClicker - Slinky` | Combat | CPS 随机噪声、Double 14ms 双击、Burst 1–3 快击、挖方块/武器/使用物品暂停 |

### 实现说明

- 项目已有 `AutoBlock - Slinky`，本轮新增独立 `AutoBlock Combat - Slinky`：差异是直接改 itemInUseCount 的假动作与独立扣包队列，类名/别名均避冲突。
- Augustus AutoGapple/AutoSoup 的 SilentSlotManager 用真实切槽近似；AutoSoup 自动开背包/合成/补货未复刻。
- Raven KillAura 只保留核心目标/旋转/攻击循环，AutoBlock 多模式、切剑延迟、HitSelect、TargetHUD 未复刻。
- Slinky AutoClicker 用 Render2D 帧时间推进点击边沿，背包拖拽填充未复刻。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 447 / 447，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.16.jar`，md5 `00c8e3ad636aed50f5331c86d615d312`，jar 内 `VERSION=B12.16`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.15 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。金苹果/汤吃完判定与丢碗、KillAura 独立循环与主 KillAura 争抢、AutoBlock 扣包队列、AutoClicker 帧时序。
- AutoGapple/AutoSoup 用真实切槽，会和 AutoWeapon/SilentMurder/其他消耗品模块争抢 hotbar。
- KillAura - RavenB4 是独立实现，不与主 KillAura 共享目标；同时开启会重复攻击/旋转。
- AutoBlock Combat 假动作直接写 itemInUseCount，可能影响真实使用物品计时。
- “所有客户端每个战斗模块 1:1”仍未完成。

## B12.15 — Augustus / RavenB4 / Slinky 战斗第六批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `AntiBot - Augustus` | Combat | TabList/ticks/非法 pitch/不落地/不挥手/无物品/无护甲/脚步综合检测；接入 TargetComponent 过滤 |
| `AutoPot - Augustus` | Combat | 自动喷溅治疗/再生/速度；Instant 纯发包切槽，背包模式交换到 hotbar 8，1 秒冷却 |
| `AutoBlock - RavenB4` | Combat | 持剑附近敌人时自动按住右键格挡，随机时长/冷却/受击松手，目标/队伍/好友过滤 |
| `TPAura - RavenB4` | Combat | 范围内玩家随机偏移瞬移并直接攻击，受击时重随机偏移 |
| `AimAssist - Slinky` | Combat | Smooth/Fixed/Instant/Silent 四模式、sticky、排序、hitbox 修正、噪声、预测、视线/武器过滤 |
| `Hitboxes - Slinky` | Combat | 每 tick 用扩张包围盒重算 objectMouseOver，持续扩大实体命中范围 |

### 实现说明

- AntiBot - Augustus 通过静态 `isBot(Entity)` 接入 TargetComponent，避免热路径线性查模块；只遍历实体集合。
- AutoPot Instant 保留 C09→C05(pitch90)→C08→C09 发包顺序；非 Instant 走真实切槽。背包模式用 windowClick 交换 hotbar 8。
- Raven AutoBlock 的 PacketQueue 延迟格挡包未复刻，只保留按键格挡状态机。
- Slinky AimAssist 的逐帧 dt/随机 walk 简化为每 tick 固定步进；Silent 走 RotationComponent。
- Slinky Hitboxes 用 objectMouseOver 重选近似引擎 hitbox query。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 441 / 441，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.15.jar`，md5 `ebc62a6f196cabcb3952607b2eb52f73`，jar 内 `VERSION=B12.15`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.14 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。AntiBot 误判/漏判、AutoPot 发包顺序与背包交换、AutoBlock 按键时序、Raven TPAura 瞬移、AimAssist Silent 旋转争用、Hitboxes 覆盖准星。
- AntiBot 的“从不落地/不挥手/无物品”等检查会把刚加载或静止玩家临时标为 bot，需实机观察误杀。
- AutoPot 背包交换模式可能与其他容器模块争抢 hotbar 8。
- Raven TPAura 直接 setPosition 到目标上方，服务器可能回拉/触发战斗检查。
- “所有客户端每个战斗模块 1:1”仍未完成。

## B12.14 — Augustus / RavenB4 / Slinky 战斗第五批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `TPAura - Augustus` | Combat | APS 控频、直线步进 C04 接近、低 hurtTime 目标过滤、攻击后原路返回；Fly/Legit/GroundSpoof |
| `Criticals - Augustus` | Combat | NoGround 改 onGround+Floating、Packet 补 6e-15 位置包、Lag 扣 C03；跳跃键/KillAura/地面/空中过滤 |
| `Hitbox - RavenB4` | Combat | 左键时扩大 collisionBorder 重射线，下一 tick 攻击；玩家/武器/好友过滤、修改 hitbox 渲染 |
| `Reduce - RavenB4` | Combat | 攻击减速按 Chance 把水平 motion 乘 reduction% 并关疾跑；失败只乘 0.6 |
| `BackTrack - Slinky` | Combat | 战斗中延迟整批收包，血量/音效放行，受击/回位停止；目标距离/hurtTime/武器/鼠标过滤 |
| `Piercing - Slinky` | Combat | 收集视线实体命中，穿好友/队友/机器人/非玩家，按 hurtTime/health 选敌，可穿方块 |

### 实现说明

- Augustus TPAura 的 AStar/六射线碰撞/调试线简化为直线步进；Legit 用 `setPosition` 近似，不是源模拟走路。
- Augustus Criticals 只复刻 NoGround/Packet/Lag 三模式；CustomPacket/PacketEdit/IntaveLowHop 未复刻。
- Slinky BackTrack 的“目标真实位置累积”简化为开始回溯时的位置框 + 整批收包延迟。
- Slinky Piercing 源引擎的第一/第二实体选择钩子，在本项目用每 tick 重算 `objectMouseOver` 近似。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 435 / 435，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.14.jar`，md5 `8b72fce634de0d447765ca7ad2b5a244`，jar 内 `VERSION=B12.14`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.13 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。TPAura 直线路径穿墙/服务器回拉、Criticals NoGround 判定、Hitbox 攻击距离、BackTrack 延迟反馈、Piercing 与 KillAura 目标选择叠加。
- TPAura 默认 Fly=true，可能穿实体/方块导致服务器拒绝或回弹；A* 未实现，复杂地形不可用。
- BackTrack 暂存整批收包，延迟期间目标动画/世界更新会停顿；与现有 BackTrack/FakeLag 叠加风险高。
- Piercing 每 tick 重算实体射线并写 objectMouseOver，可能覆盖其他模块的准星结果。
- “所有客户端每个战斗模块 1:1”仍未完成。

## B12.13 — Augustus / RavenB4 / Slinky 战斗第四批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `Velocity - Augustus` | Combat | Basic/Legit/Push/Reverse/Spoof/Water/Ladder/Custom 改写 S12 motion；Spoof 取消包后主线程应用 |
| `BowAimbot - Augustus` | Combat | Old 距离俯角 / New 抛物线采样；FOV yaw/pitch、MoveFix、满蓄力自动松弓 |
| `JumpReset - RavenB4` | Combat | S12 记录击退，S27 爆炸 6 格内排除；跳跃后水平击退减少≥3% 才触发 |
| `AntiKnockback - RavenB4` | Combat | S12/S27 触发，缩放击退并暂存后续收包 Delay ms；地面/空中/下落/燃烧/爆炸过滤 |
| `LagRange - Slinky` | Combat | 10–15 格接近时暂存发包，攻击/停疾跑/喷溅药水冲队列；第三人称服务端位置框 |
| `KnockbackDelay - Slinky` | Combat | 条件满足时把自己的 S12 及后续收包暂存；空中模式从批次首包开始，目标/武器/鼠标/概率过滤 |

### 实现说明

- Augustus Velocity 的 20 个反作弊专用模式未全部复刻，保留常用 8 个；爆炸包只参与 AntiKnockback 延迟，不做 motion 改写。
- Augustus BowAimbot New 的 ProjectileSimulator 简化为速度 3/重力 0.05/阻力 0.99 采样；Old 保留距离*0.11 俯角公式。
- Raven AntiKnockback 的完整 TreeMap 延迟/伤害 boost/Lobby 检测简化为 ConcurrentLinkedQueue + 截止时间。
- Slinky LagRange/KnockbackDelay 的随机 walk 概率简化为均匀随机；收/发包队列均在 Netty 入队、主线程到期回放。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 429 / 429，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.13.jar`，md5 `64d324420043fa764122e0538fdfd135`，jar 内 `VERSION=B12.13`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.12 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。Velocity 改包是否被服务端接受、BowAimbot 弹道、JumpReset helps 阈值、两个延迟队列与 Blink/FakeLag/BackTrack 叠加。
- AntiKnockback/KnockbackDelay 会暂存包括血量/状态在内的后续收包，延迟期间客户端看到的世界状态可能短暂停顿。
- LagRange 暂存所有发包而不只 C03，攻击包通过 flush 标志放行；极端网络条件下可能造成队列积压。
- BowAimbot Old 是 Augustus 的经验公式，不是精确弹道，远距离/移动目标可能偏。
- “所有客户端每个战斗模块 1:1”仍未完成。

## B12.12 — Augustus / RavenB4 / Slinky 战斗第三批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `MoreKB - Augustus` | Combat | 9 种疾跑重置模式、Reset time/ticks、Double reset、Fail reset、仅疾跑/仅 KB 附魔/非点击 |
| `SilentMurder - Augustus` | Combat | 只发 C09 切 Murder 武器槽，不改 currentItem；TickDelay、Timer 补 1 tick、平衡扣回 |
| `AutoClicker - RavenB4` | Combat | 左右独立 CPS、慢速阶段/额外延迟、jitter、block hit、挖方块/武器/目标过滤 |
| `Reach - RavenB4` | Combat | Min/Max 随机距离实体射线，覆盖 objectMouseOver/pointedEntity；武器/移动/疾跑/穿墙过滤 |
| `TimerRange - Slinky` | Combat | 两种 Timer 突进/冻结顺序、发包队列、准星命中补攻击、格挡充能、冷却 |

### 实现说明

- Augustus MoreKB 的多选权重模式简化为单一 Mode；保留 9 种动作与 Double/Fail 时序，LegitSneak 隐藏眼高未复刻。
- Augustus SilentMurder 的 Murder 武器表按 MurdererFinder 重建；本 jar 缺 `Items.cooked_beef`，改用 ID 320。
- Raven AutoClicker 的 Forge MouseEvent/鼠标缓冲区反射改为 KeyBinding 直接调度；慢速阶段与额外延迟保留。
- Slinky TimerRange 的 AABB 射线/摩擦预测简化为水平速度估算；冻结发包用 ConcurrentLinkedQueue，结束按原序 sendNoEvent。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 423 / 423，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.12.jar`，md5 `7a9bda122a693363216303591e4724ff`，jar 内 `VERSION=B12.12`，zip/脚本/JSON 检查通过 |
| 版本同步 | 六处一致，旧 B12.11 jar 已移出包目录 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。MoreKB 9 模式实际击退、SilentMurder 纯发包切槽是否被服务端接受、AutoClicker 与物理鼠标状态、Reach 覆盖 objectMouseOver 的副作用、TimerRange 冻结/补 tick 手感。
- TimerRange 冻结期间暂存所有发包，若与 Blink/FakeLag/断线重连叠加可能造成长队列；换世界会清空。
- MoreKB 的 Double reset 使用简化触发条件，不是 Augustus 完整 TickCounter/随机分布实现。
- SilentMurder Timer 平衡扣回只在 PreUpdate 生效，未验证不同服务器 tick 时序。
- “所有客户端每个战斗模块 1:1”仍未完成。

## B12.11 — Augustus / RavenB4 / Slinky 战斗第二批

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `GommeMode - Augustus` | Combat | 目标 hurtTime>=6 后切最高伤剑/第一把斧；吃东西/挖方块时让位 |
| `KeepSprint - Augustus` | Combat | 分别设置地面/空中攻击减速与 sprint；Smart 在近距锁定时保留原版减速 |
| `AimAssist - RavenB4` | Combat | 最小 yaw 夹角选目标、0.3+14.7*s² 速率、GCD 对齐、 Silent/可见视角、隐形/怪物/队伍过滤 |
| `ClickAssist - RavenB4` | Combat | AWT Robot 双击；左右概率、武器/目标/方块/CPS>5/创造模式过滤 |
| `HitSelect - Slinky` | Combat | Trade/Crit 两种出刀决策、暂停/受击延迟/取消率/假挥手/每 tick 一次决策 |
| `AutoWeapon - Slinky` | Combat | 准星持续指向玩家若干 tick 后切第一把剑/斧；好友/队友/机器人过滤 |

### 实现说明

- Raven AimAssist 的 Silent aim 用 RotationComponent；非 Silent 直接写 `pl/rotationPitch`，GCD 用 mouseSensitivity 计算。
- Raven ClickAssist 依赖系统 Robot；macOS 未授予辅助功能权限时自动关闭。MouseButtonEvent 只报按下，Robot 补击在下一 tick 释放。
- Slinky HitSelect 使用 AttackEvent 取消；Target 取 KillAura 目标或准星实体，Use server time 用 hurtTime==10。
- Slinky AutoWeapon 的 Weapons 模块简化为「第一把剑优先，否则第一把斧」。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 418 / 418，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.11.jar`，md5 `fe9b8419fc93cb7efdacaf58265fe63e`，jar 内 `VERSION=B12.11` |
| 版本同步 | 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。Robot 在 macOS 的实际权限/双击行为、HitSelect 取消与 KillAura 攻击事件顺序、GommeMode 切武器时机、KeepSprint 与现有 KeepSprint 叠加。
- KeepSprint Smart 只做近距离实体近似，不复刻 Augustus 的下一 tick 碰撞盒预测。
- AimAssist Silent 只覆盖旋转，不接管 objectMouseOver 的实体射线（源有专门 override）。
- ClickAssist 可能与系统鼠标设置/其他点击模块互相抢 Robot 事件。
- “所有客户端每个战斗模块 1:1”仍未完成。

## B12.10 — Augustus / RavenB4 / Slinky 战斗优先批次

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `WTap - RavenB4` | Combat | pending 延迟重置、两次重置间隔、Silent 取消 SprintEvent；玩家目标/受伤时间/背对目标过滤 |
| `Displace - RavenB4` | Combat | Left/Right/Random/Void 偏转攻击 yaw；Hide rotations 把 C03 排队 2 tick 后原序放行；方向箭头 |
| `SprintReset Combat - Slinky` | Combat | PreMotion 版 Slinky SprintReset；Forward/Sneak/Sprint 三模式、随机化、受击当 tick 启动、武器限定 |
| `Criticals - Slinky` | Combat | Packet 扣住下落 C03 到预算时长；Timer 降速+boost 补偿；每 10 tick 概率、鼠标/武器/近期攻击过滤 |
| `KBDisplacement - Augustus` | Combat | Constant 随机 80–100° / Dynamic 采样击退坠落方向；Force Attack 补刀；仅 KillAura 目标/最大 hurtTime |
| `ProjectileAimBot - Augustus` | Combat | KillAura 远程目标优先，线性预测+抛物线采样，自动切雪球/鸡蛋槽并每 10 tick 出手 |

### 实现说明

- 用户明确要求 Augustus / RavenB4 / Slinky 优先且允许重复变体，本轮 2 家各 2 个。
- 项目已有 `movement/SprintResetSlinky`（PreUpdate 版），本轮新增 Combat 分类 PreMotion 版，类名/别名均加 `Combat` 避免冲突，行为与默认值不同。
- Augustus ProjectileAimBot 的完整 ProjectileSimulator/EntityMovementPredictor 简化为线性位移 + 速度 1.5/重力 0.03/阻力 0.99 的 pitch 采样。
- Augustus KBDisplacement Dynamic 简化为水平击退速度+摩擦+落点高度采样；热键方向组/指南针 HUD 未复刻。
- Raven Displace 的 AimAssist/AutoClicker 专用触发入口统一走 AttackEvent；Void 用四周最低方块面近似；C03 队列在 Netty 入队、主线程到期放行。
- Slinky Criticals Packet 用 ConcurrentLinkedQueue 保存被取消的 C03，按每包预算时长到期原序 `sendNoEvent`；Timer 每 tick 近似累加 boost。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 412 / 412，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.10.jar`，md5 `27120bbd371543a3ebd0b50241cffb72`，jar 内 `VERSION=B12.10` |
| 版本同步 | 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块。WTap 的 SprintEvent 取消是否命中正确时机、Displace 的 2 tick 队列是否造成位置回弹、Criticals 队列与 FakeLag/Blink 叠加、KBDisplacement 偏转后能否命中、ProjectileAimBot 弹道落点。
- Criticals Packet 队列没有世界代际标签；换世界时已清空，但极短跨世界竞态未做实机验证。
- ProjectileAimBot 默认 Auto Throw=true，会和 AutoProjectile - MoonLight / 手动投掷争抢物品使用状态。
- KBDisplacement Dynamic 不是 Augustus 完整模拟器，边缘坠落分数可能选错方向。
- “所有客户端每个战斗模块 1:1”仍未完成；本轮只覆盖 6 个，后续继续。

## B12.9 — 战斗变体第三批（MoonLight / LeaderClient）

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `AutoProjectile - MoonLight` | Combat | 雪球/鸡蛋自动投掷，Silent/Always，FOV/范围/延迟/切回延迟/速度预测；KillAura/Scaffold/Freeze 活动时让位 |
| `Annoy - MoonLight` | Combat | KillAura 目标超过 3 格时按 Delay 朝他脚下 1.6 格射线放方块，真实切槽放置后还原 |
| `JumpReset - LeaderClient` | Combat | S12/S27 击退包触发，hurtTime>=7，按概率在地面+前进+疾跑且无水/岩浆/网/跳跃药水时置 jump |
| `TargetStrafe - LeaderClient` | Combat | 圆周 Points 候选点、最近点相邻方向、撞墙/落水反向、Strafe 纯前进；可选画点圈 |
| `AimAssist - LeaderClient` | Combat | 攻击键触发/松手 350ms 窗口，H/V 速度分开、Smoothing 包围盒插值、攻击距离优先、武器/工具/队伍/机器人过滤 |

### 实现说明

- MoonLight 的 ItemSnowball/ItemEgg 类在本 jar 被裁掉，按 `Items.snowball / Items.egg` 判断（javap 核实）。
- MoonLight AutoProjectile 的静默切槽用真实 `currentItem + syncCurrentPlayItem`，与 AutoRod - MoonLight 一致；没有使用不存在的 SpoofSlot。
- Annoy 源用 `cancel` 标志抑制 KillAura 攻击，本项目 KillAura 无对应接口，未复刻。
- Leader TargetStrafe 的 LongJump 条件简化为模块开启；Show Target 仅保留 Default 单色点圈，不复刻 HUD 团队色/目标色。
- Leader AimAssist 的 `getRotationsToBox` 简化为「最近点↔中心按 Smoothing 插值」；Reach 模块联动简化为固定 3.0 格；KeyEvent 计时用攻击键上升沿近似。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 406 / 406，0 重复注册，0 重复 import |
| 别名审计 | 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；仅既有 OptiFine 缺纹理提示 |
| 安装包 | `AxtroxxClient-B12.9.jar`，md5 `d6dde5b30a60fa359a0d743ab662899b`，jar 内 `VERSION=B12.9` |
| 版本同步 | 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：全部新增模块，尤其投掷/放方块落点、击退包触发时序、Strafe 与现有 TargetStrafe 同时开启时的输入争用。
- Annoy 是恶心人用途，放方块消耗方块且可能触发反作弊。
- AimAssist 直接写 `pl/rotationPitch`，实际表现为客户端可见的缓慢转视角，不是严格 silent。
- “所有客户端每个战斗模块 1:1”仍未完成；用户最新要求 Augustus / RavenB4 / Slinky 优先，并明确允许重复变体，下一轮照此执行。

## B12.8 — 战斗变体第二批（MoonLight / LeaderClient / Spicy）

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `BowAimBot - MoonLight` | Combat | 仅拉弓时生效；FOV 180 / Range 30（上限 200）/ Predict Size 2 速度外推落点；Silent/Strict 移动修正 |
| `Critical - MoonLight` | Combat | Jump / AutoFreeze / AutoSpeed 三模式；hurtTime==9 补暴击粒子；AutoFreeze 联动 Freeze - MoonLight，AutoSpeed 强制开关 Speed（与源一致） |
| `WTap - LeaderClient` | Combat | 攻击包触发，Delay 5.5 tick 后 Duration 1.5 tick 内清零 moveForward；500ms 防抖；与 ghost 的松键 WTap 行为不同 |
| `Regen - Spicy` | Combat | POST 阶段狂发 C03(onGround=true)；Potion 模式仅再生生效时发 60 包并同步递减 duration；保留卡方块判定与漏斗整格特判 |
| `Freeze - MoonLight` | Movement | 锁定位置/速度、取消 C03；放置包视角变化时补发 GCD 对齐 Look+空放置；S08 回位包自动关闭（Critical AutoFreeze 的依赖） |

按用户要求继续保留来源客户端变体，不合并同功能模块。

### 实现说明

- Spicy 源调用私有 `deincrementDuration()`，本 jar 的 `PotionEffect` 无该方法（javap 核实），直接写公开 `duration` 字段，语义相同。
- MoonLight BowAimBot 的贝塞尔/弹性平滑参数族（16 个滑条）简化为单一 Rotation Speed；移动修正 Silent→NORMAL、Strict→TRADITIONAL。
- MoonLight Critical 的 AutoFreeze/AutoSpeed 需要 Freeze/Speed 模块：Freeze 本轮一并移植，Speed 复用现有 `movement/Speed`。
- 发包监听器（WTap 触发、Freeze 补发包/回位关闭）全部经 `MainThreadUtil.run` 回主线程；取消包动作留在 Netty 线程同步执行。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 401 / 401，0 重复注册，0 重复 import |
| 别名审计 | 307 个字面别名 + 116 个语言键别名，0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常；OptiFine 缺纹理/shader 提示与 B12.7 日志一致，为既有环境噪声 |
| 安装包 | `AxtroxxClient-B12.8.jar`，md5 `12fd55d30c0ef58b845c91cd852325ad` 与 build jar 一致，jar 内 `VERSION=B12.8`，zip 完整性通过，旧 B12.7 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：全部新增战斗行为。Regen - Spicy 默认 3000 包/tick 与源一致，极易被服务端/反作弊踢出，仅适合无检查环境。
- Freeze - MoonLight 取消全部 C03，开启期间服务端看不到任何移动；与 KillAura 旋转包（C04/C05/C06 均继承 C03）一起被取消，属源行为。
- Critical AutoSpeed 会在无目标时强制关闭 Speed，即使用户手动开启（与源一致，已注明）。
- BowAimBot 预测为线性速度外推，未复刻源的弓弹道抛物线求解。
- “所有客户端每个战斗模块 1:1”仍未完成；本轮新增 5 个，后续继续按来源补齐。

## B12.7 — 战斗模块客户端变体批次

### 新增模块

| 模块 | 分类 | 来源与行为 |
|---|---|---|
| `AimBot - Hydrogen` | Combat | 距离/血量选择、目标小值优先、玩家/怪物开关、可见/存活过滤、点击时触发、正弦偏移 |
| `Aimbot - Spicy` | Combat | 按实体逐个计算 yaw/pitch 差值并直接增量修正，保留无排序、按视野距离回退 3 格的行为 |
| `TargetSelect - Hydrogen` | Combat | 中键指向实体设为优先目标；AimBot - Hydrogen 可只锁定该目标 |
| `AutoLava - LeaderClient` | Combat | 近距地面玩家脚下放置岩浆，支持旋转、自动切槽、队伍/好友/落地过滤 |
| `TargetArea` | Combat | X/Y/Z 区域限制 KillAura 与 AutoProjectiles 目标；Reverse 时只选区域外 |
| `TntBlock` | Combat | 附近 TNT 低引信时按间隔使用武器格挡 |
| `SilentMurder` | Combat | 攻击前按物品名切武器槽并发送切槽包，下一 tick 切回 |

按用户最新要求，本轮保留来源客户端变体，不再把同功能变体合并。AutoProjectiles 已接入 TargetArea 过滤；AimBot - Hydrogen 与 TargetSelect - Hydrogen 通过静态优先目标联动。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 396 / 396，0 重复注册，0 重复 import |
| 别名审计 | 431 个别名 0 冲突 |
| 监听器审计 | 0 未赋值 Listener |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常、0 `[Event]` 报错；OptiFine 缺纹理/shader 提示为既有环境噪声 |
| 安装包 | `AxtroxxClient-B12.7.jar`，md5 `d2bd0be11a6d0a7ef067320ec4a99acf` 与 build jar 一致，jar 内 `VERSION=B12.7`，zip 完整性通过，旧 B12.6 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：全部战斗行为，尤其直接写视角的两个 Aim 变体与 KillAura/RotationComponent 同时开启时的旋转争用。
- AutoLava 使用 `sendUseItem` 而不是原版的右击延迟计时器注入，落点与原版可能有偏差。
- TntBlock 未复刻 Augustus 的爆炸伤害计算，仅按距离/引信触发格挡。
- “所有客户端每个战斗模块 1:1”尚未完成；本轮只新增 7 个模块/变体，后续需继续按来源补齐。

## B12.6 — Augustus 缺口移植第一批

### 背景

用户提供了 `Augustus/openaugustus-b4.23.3`（4897 文件、289 个模块文件、含 Baritone/ONNX/cosmetics/vendor 等子系统）。该目录是 Augustus 的**去混淆恢复源码**，整库直接复制会破坏 Axtroxx 构建，也违反项目既定“不破解闭源客户端”红线。本轮只做行为参考与独立重写，不复制源码结构。

与 Axtroxx 现有 385 个模块做名字/别名归一化差集，仍有 167 个文件级候选；大量已由现有模块以不同名称覆盖。第一批只选不依赖外部子系统的 4 项。

### 新增模块

| 模块 | 分类 | 行为 |
|---|---|---|
| `SkinDerp` | Render | 按延迟隐藏/恢复本地皮肤层（披风、外套、袖子、裤腿、帽子），禁用时恢复原模型部件状态；不含 Augustus 的皮肤上传 |
| `EnderPearlNotify` | Combat | 扫描附近玩家手持末影珍珠，按玩家名冷却去重，支持聊天/Toast 与死亡玩家开关 |
| `BeverageNotify` | Combat | 扫描附近玩家正在喝的药水，提示物品名，按玩家名冷却去重 |
| `NoScreenClosing` | Player | 按当前界面类型拦截服务端关窗包，覆盖背包/箱子/聊天/其它 |

`AutoSoup` 已存在原生实现，本轮误建的同名 combat 变体已移出，避免重复注册。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 389 / 389，0 重复注册，0 重复 import |
| 别名审计 | 424 个别名 0 冲突 |
| 监听器审计 | 0 未赋值 Listener |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常、0 `[Event]` 报错；OptiFine 缺纹理/shader 提示为既有环境噪声 |
| 安装包 | `AxtroxxClient-B12.6.jar`，md5 `a9dceac1417e779374dfa750ac189985` 与 build jar 一致，jar 内 `VERSION=B12.6`，zip 完整性通过，旧 B12.5 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：四个模块的收包/扫描/模型层行为；SkinDerp 会修改 GameSettings 模型部件并可能触发原版 C15 同步。
- NoScreenClosing 在 Netty 线程读取当前界面引用；只做取消判断，不写界面状态。
- EnderPearlNotify/BeverageNotify 只检测客户端可见附近玩家，不保证覆盖隐身或未加载实体。
- Augustus 缺口仍未全量移植；依赖 Baritone、ONNX、Cosmetics、Vendor/Auth、着色器与 Augustus 事件总线的功能需要单独设计或跳过。

## B12.5 — 性能曲线、聊天过滤、自动重连与罗盘

### 新增模块

| 模块 | 分类 | 行为 |
|---|---|---|
| `PerformanceGraph` | Render | Ping/FPS/内存曲线，2Hz 采样、环形历史、自动量程，支持采样数与背景配置 |
| `ChatFilter` | Render | 关键词、正则和常见广告特征过滤；只取消本地收包，不回发服务器 |
| `AutoReconnect` | Player | 普通踢出后按延迟自动重连，最多尝试 N 次；封禁/权限/登录/验证类提示不重试 |
| `Compass HUD` | Render | 罗盘八方向与 0–359° 朝向，可选俯仰角，支持拖动与背景 |

### 边界与性能

| 位置 | 内容 |
|---|---|
| `PerformanceGraph` | Tick 只采样环形数组，渲染帧不分配历史集合；量程按当前样本计算 |
| `ChatFilter` | 关键词/正则仅在设置变化时重新解析；空关键词不会误吞全部聊天 |
| `AutoReconnect` | 只在 `GuiDisconnected` 出现后切换重连界面；使用踢出时捕获的 ServerData，避免断线后对象被清空 |
| `Compass HUD` | 方向/角度/俯仰变化时才重建文本，静止时不拼字符串 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 385 / 385，0 重复注册，0 重复 import |
| 别名审计 | 420 个别名 0 冲突 |
| 监听器审计 | 0 未赋值 Listener |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常、0 `[Event]` 报错；OptiFine 缺纹理/shader 提示为既有环境噪声 |
| 安装包 | `AxtroxxClient-B12.5.jar`，md5 `47a60bfe96ca9f5bc617ff2d9b9559ee` 与 build jar 一致，jar 内 `VERSION=B12.5`，zip 完整性通过，旧 B12.4 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：自动重连与服务器踢出流程、聊天过滤规则、曲线 HUD 布局；需要进服或断线测试。
- AutoReconnect 仅识别常见封禁/权限/验证短语，服务端自定义封禁文本仍可能触发重试。
- PerformanceGraph 的 Ping 使用玩家列表响应时间，离线或未加载玩家列表时显示 0。
- NoFog 仍无可用世界渲染前钩子，本轮未处理。

## B12.4 — 击杀信息、浮动伤害与聊天时间戳

### 新增模块

| 模块 | 分类 | 行为 |
|---|---|---|
| `KillFeed` | Render | 右上角击杀卡片，最多 5 条/10 秒，滑入与淡出，支持自动定位或拖动 |
| `DamageNumbers` | Render | 攻击后读取目标血量差，在实体上方投影浮动伤害数字，按伤害分级着色 |
| `ChatTimestamp` | Render | 服务端聊天前加本地 HH:mm / HH:mm:ss 时间戳；聊天组件修改回主线程 |

### 视觉增强

| 位置 | 内容 |
|---|---|
| `NotificationComponent` | 模块开关通知按 tick 聚合：单条显示模块名，多条显示 Enabled/Disabled N mods；非主线程调用自动排队 |
| `Interface` | Toggle Notifications 改为调用聚合接口，不再逐条创建通知 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 381 / 381，0 重复注册，0 重复 import |
| 别名审计 | 416 个别名 0 冲突 |
| 监听器审计 | 0 未赋值 Listener |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常、0 `[Event]` 报错；OptiFine 缺纹理/shader 提示为既有环境噪声 |
| 安装包 | `AxtroxxClient-B12.4.jar`，md5 `f0fd81ad71aab1d206c7595763498999` 与 build jar 一致，jar 内 `VERSION=B12.4`，zip 完整性通过，旧 B12.3 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：击杀检测依赖实体离开 loadedEntityList，区块卸载也可能触发 KillFeed；DamageNumbers 依赖血量同步到客户端，可能延迟或漏报。
- DamageNumbers 只显示玩家主动攻击后的血量差，不区分环境伤害、护甲吸收或吸收心。
- ChatTimestamp 包装聊天组件后，其他聊天改写模块的组合顺序未实机验证。

## B12.3 — 背包预览、药水时间条与堆叠 Toast

### 视觉更新

| 来源 | 内容 |
|---|---|
| Augustus | 新增 `Hotbar Preview`：热键栏上方 3×9 背包格，支持缩放、背景、自动定位/拖动位置；物品引用每 2 tick 缓存，渲染帧不扫描背包 |
| Augustus | `Potion HUD` 新增 `Timeline`：药水图标、名称/等级、剩余时间与进度条，低时长变红，无限药水显示 ∞；List/Compact 同步支持无限时长 |
| Slinky | `NotificationComponent` 改为最多 5 条同时显示的堆叠 Toast：滑入/淡出、主题色侧条、倒计时进度、长文本截断与 10 条环形上限；保留原 `a/e` API |

### 修正

| 位置 | 根因与改法 |
|---|---|
| `HotbarPreview` | 自动定位同步 `apP/atg/aQX/aHe`，关闭自动定位后拖动不会跳回旧坐标 |
| `PotionHUDBase` | 最大时长按效果实例记录，并用可复用 IdentityHashMap 清理过期实例，避免长期刷新后无界增长 |
| `NotificationComponent` | Toast 宽度按屏幕限制并截断超长标题/正文，避免超出右边界 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 378 / 378，0 重复注册，0 重复 import |
| 别名审计 | 413 个别名 0 冲突 |
| 监听器审计 | 0 未赋值 Listener |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常、0 `[Event]` 报错；OptiFine 缺纹理/shader 提示为既有环境噪声 |
| 安装包 | `AxtroxxClient-B12.3.jar`，md5 `bb3ac3000937ec2521a39999063f9c61` 与 build jar 一致，jar 内 `VERSION=B12.3`，zip 完整性通过，旧 B12.2 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：背包物品渲染、药水图标/进度、Toast 堆叠与动画；需要进服查看实际布局和 GL 状态。
- Toast 长文本采用单行截断，不做换行；最多显示 5 条，更多消息排队等待。
- 背包预览最多引入 100ms 的物品更新延迟，用于避免每帧读取背包。

## B12.2 — 渲染/Tick 性能优化与四来源视觉移植

### 性能优化

| 位置 | 优化 |
|---|---|
| `FlightPrediction` | 6 组跳跃初速度 × 60 tick 的累积位移改为静态查表，消除每个候选点约 1830 次重复递推；保留原 float 运算顺序 |
| `XRayBase` | 全量扫描改 2ms/tick 分片，跳过未加载区块，扫描期间继续渲染旧结果；恢复原 x-y-z 顺序与负坐标截断方式 |
| `XRayBase` 渲染 | 颜色改静态透明常量，包围盒改坐标重载，去每矿 AABB/BlockPos/Color 分配 |
| `Interface` | 复用 activeEntries，去掉每 tick Stream/ArrayList；仅在标签、宽度、显示模式变化时重排，Only bound 模式保持每 tick 更新 |
| `SigmaRing` | GL 渲染器字符串延迟缓存，64 段 sin/cos 预计算，去每顶点 Color 与三角函数 |
| `JumpCircles` | 主题色按 50ms 缓存为 int，角度查表，模块引用缓存，去每顶点 Vector2d/Color/三角函数 |
| `Spotify` | 歌词换行按文本/宽度/字号/缩放缓存，白色文字颜色改位运算，去每行 Color 分配 |
| `Streamer` | `replaceFirst` 改字面量 `replace`，只在名字实际变化时新建聊天组件 |
| `UserLookupComponent` | known 改并发 Set，去字符数组与正则替换，删除未使用的 JSON 字符串构建 |
| `BotManager` | 增加 entityId→标记计数反向索引，实体判断从遍历所有检查器列表改为 O(1) |
| `PlayerData` / `CheatDetector` | 附近玩家统计改标量循环，去玩家表复制、Stream/List 与每包 lambda |

JFR 启动采样 34 秒：客户端专属 CPU 样本不明显，启动分配主要集中在 Minecraft 模型/HashMap 初始化；本轮优化依据为静态热路径与调用频率，不声称实测帧率提升。

### 视觉更新

| 来源 | 内容 |
|---|---|
| Augustus | 新增 `Crosshair`：Cross/T/Dot、线宽/间隙/缩放、阴影、命中扩散变色；仅在实际绘制条件满足时替换原版准星，并刷新 HUD 缓存 |
| Slinky | 新增 `ProjectileIndicators`：箭/火球/末影珍珠方向箭头与距离标签，支持仅接近、距离/半径/缩放和种类开关 |
| Opai 合法视觉参考 | `Target HUD` 新增 `Opai` 模式：头像、四件盔甲、平滑血条、主题色数字、距离和攻击后 3 秒保留；未读取或反编译闭源 Opai jar |
| driplite 配置 | 新增 `Driplite` 青色主题，主色 RGB(35,158,199)，辅色 RGB(18,92,122)；driplite 无可信源码/截图，未声称 1:1 复刻 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 377 / 377，0 重复注册，0 重复 import |
| 别名审计 | 412 个别名 0 冲突 |
| 监听器审计 | 0 未赋值 Listener |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常、0 `[Event]` 报错；OptiFine 缺纹理/shader 提示为既有环境噪声 |
| 安装包 | `AxtroxxClient-B12.2.jar`，md5 `fe81b2cb4cecc10610edc3bb1ca37058` 与 build jar 一致，jar 内 `VERSION=B12.2`，zip 完整性通过，旧 B12.1 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：全部视觉模块与性能热路径；需要进服查看准星、箭头、目标卡、XRay、Interface 和 SigmaRing 实际表现。
- driplite 仅有配置色值，没有可靠游戏截图/源码；Opai 仅使用 AirClient 中合法开放的视觉参考。
- JFR 只覆盖启动，不代表游戏内帧时间；未声称具体 FPS/GC 百分比提升。

## B12.1 — 网络线程、生命周期与输入热路径查修

### 修正

| 位置 | 根因与改法 |
|---|---|
| `EntityTickComponent` / `InventorySync` | 收发包在 Netty 线程直接写实体速度/标记和容器 transactionID；改为主线程执行，并校验 world 与启用代次 |
| `MatrixFlight` / `Matrix2LongJump` | S08 排队任务只判空，切服或快速重启用会传送新玩家；增加 world/generation 复核与事件入口判空 |
| `Timer` | 补偿结束在 Netty 线程写 timer/toggle；改主线程并复核代次。Watchdog 用独立标记记录 stepHeight 修改，选项关闭或模块禁用都恢复；事务队列切世界清空 |
| `GrimLongJump` / `Watchdog2LongJump` | 击退包在 Netty 线程 toggle/写 motion；取消仍同步，状态修改回主线程并校验 world/generation；补禁用判空、计时器恢复和静态计数重置 |
| `VulcanVelocity` / `WatchdogVelocity` | backtrack 的世界实体遍历、目标距离和包回放移到主线程；motion 任务补 world/generation；禁用/切世界清队列并重置回溯计时 |
| `AntiKnockbackBase` / `BackTrackBase` / `FakeLagBase` / `DelayVelocity` | 延迟包只带执行时间，切世界后会注入新世界；队列项附带 world，过期世界包丢弃；DelayVelocity 改并发队列 |
| `MurderMystery` | Netty 直接查世界和写聊天；改为主线程执行，禁用/切世界清 announced，并加 generation 防旧任务复活 |
| `Spotify` | 歌词、封面、OAuth 线程非守护，禁用不关授权服务；统一守护线程，禁用停止 8888 服务并使在途请求代次失效 |
| `Chat` | `/` 和 `.` 在 KeyboardInput 与 GuiKey 双写，非聊天 GUI 也可能发送消息；起始字符只在正确界面写入，无界面 `/` 单独预填 |
| `AxtroxxClickGUI` | GUI 初始化被丢进共享后台池，首帧与 moduleList 并发；改回主线程同步初始化 |
| `Scaffold` | 无玩家时开关模块 NPE；鼠标绑定键码被传给 Keyboard；timer 改回 1 或目标失效不复位。补判空、鼠标键判断和实际 timer 档位恢复 |
| `Manager` | 空闲时每 tick 全量扫背包，切世界保留 open/pendingClose；数量统计合并进单遍扫描，无工作时按 delay 调度下一次，切世界/禁用重置容器状态 |
| `ChestESP` | 箱子渲染后 alpha/blend 被关闭并污染后续绘制；保存状态并在 finally 用 GlStateManager 恢复，队列执行前复核 world |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 375 / 375，0 重复注册，0 重复 import |
| 别名审计 | 410 个别名 0 冲突 |
| 监听器审计 | 0 未赋值 Listener |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常、0 `[Event]` 报错；OptiFine 缺纹理/shader 提示为既有环境噪声 |
| 安装包 | `AxtroxxClient-B12.1.jar`，md5 `78510d372a5807fc51fdcb8eed788910` 与 build jar 一致，jar 内 `VERSION=B12.1`，zip 完整性通过，旧 B12.0 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：所有网络/移动/背包行为；需要进服验证 Matrix、Grim、Watchdog、Timer、Manager、NoWeb 等模块。
- Vulcan/WatchdogVelocity 的 backtrack 世界访问已移主线程，但收包时的条件判断仍读取玩家状态，未声称完成全面线程化改造。
- ServerFinder 的无界任务队列与 Spotify 之外的其它后台任务未在本轮处理；NoFog 仍缺世界渲染前钩子。

## B12.0 — ChatCopy / TabList / FullDebugInfo + 跨层语义查修

### 新增模块

| 模块 | 分类 | 行为 |
|---|---|---|
| `ChatCopy` | Render | 给玩家/系统聊天追加可点击复制按钮，通过原版 `SUGGEST_COMMAND` 填入输入框；装饰与清理都在主线程，禁用/切世界移除 |
| `TabList` | Render | 常驻玩家列表，支持缩放、1–4 列、最大行数、Ping、背景和拖动位置；网络数据每 500ms 刷新，渲染帧不排序 |
| `FullDebugInfo` | Render | 同时清除玩家 `hasReducedDebug` 与本地 `reducedDebugInfo`；记录服务端/本地原值，禁用恢复，不发包 |

参考 OpenAugustus，独立重写；没有引入 Mixin、新资源或新依赖。

### 修正与优化

| 位置 | 根因与改法 |
|---|---|
| `NoWeb` | 旧实现 Strafe 恢复早于 `moveEntity` 的蛛网分支，实际无效；改用玩家专属 `MoveEvent`，在 `super.moveEntity` 前按强度补偿水平位移与动量，垂直仍乘 0.05 并清零 |
| `Nuker` | generation 校验覆盖 Nearby 每个方块、Teleport 寻路往返和挥臂；禁用/快速重启用不会让旧任务继续发包。强制飞行按令牌恢复，旧恢复任务不会关闭新 Teleport 的飞行状态 |
| `ConfigFile` / `ConfigManager` / `Config` | 后台只解析 JSON，模块 setEnabled、事件与聊天回主线程；ConfigManager 缓存实例并防路径穿越；同路径锁防 `.tmp` 争抢；主线程生成快照，守护单线程按提交顺序写盘，退出先排空异步写；修复裸 `.config` 越界和 BoundsNumberValue 上界未重置 |
| 三个 ClickGUI 入口 | 关闭时先在主线程生成配置快照，再交给有序写盘队列，避免后台读取混合状态 |
| `BetterTitle` | 修正 Override Time 设置可见条件；全 `-1` 时序不再先清空标题；保留跨世界校验 |
| `ChatCopy` | 收包线程只捕获消息，聊天组件与 IdentityHashMap 的装饰/清理全部回主线程 |
| `SpinBot` | 单帧旋转增量最多 100ms，背包/失焦恢复后不会一次性补转整段暂停时间 |
| `FakeCoordinates` | 非随机模式只在整数坐标变化时重算字符串和拖动区域尺寸 |
| `ProjectionComponent` | 双缓冲复用 Map/Projection，角点改标量循环与临时向量，去每实体 AABB/List/8 个 Vector3d；提高 Render2D 优先级，缺失实体直接补算，消除固定一帧延迟 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 375 / 375，0 重复注册，0 重复 import |
| 别名审计 | 410 个别名 0 冲突 |
| 监听器审计 | 0 未赋值 Listener |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常、0 `[Event]` 报错；OptiFine 缺纹理/shader 提示为既有环境噪声 |
| 安装包 | `AxtroxxClient-B12.0.jar`，md5 `370e5a1db73d8dd51acd6c5d68bbe99b` 与 build jar 一致，jar 内 `VERSION=B12.0`，zip 完整性通过，旧 B11.9 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法与 JSON 检查通过 |

### 风险（含未验证项）

- **未实机验证**：三个新模块、NoWeb 不同强度、Nuker Teleport 飞行恢复、配置后台加载/写盘顺序、Title 默认时序；需要进服操作确认。
- `NoWeb` 的中间强度是线性补偿近似，不声称与原版蛛网物理 1:1。
- `NoFog` 仍有已确认问题：唯一 Render3D 钩子在世界渲染之后，无法关闭世界雾；本轮未假装修复，需后续补世界渲染前钩子。

## B11.9 — 深度查修：生命周期、跨世界状态与并发写盘

### 修正

| 位置 | 根因与改法 |
|---|---|
| `Nuker` | 工作线程只检查开模块瞬间的状态，禁用后仍可能继续发包；新增 `running` 标记，禁用立即置 false，扫描每层检查并停止后续挖掘包 |
| `ProjectionComponent` | 切世界后缓存仍持有旧实体；`WorldChangeEvent` 同时清空待投影表与上一帧快照 |
| `OreESP` | 切世界后旧矿物坐标会被带到新世界；取消分片扫描并清空结果 |
| `TargetCircle` | 只检查目标非空，跨世界旧目标仍可绘制；增加死亡、血量与世界对象检查 |
| `ArrowDodger` | 冷却时间与跳跃/侧跳意图没有生命周期边界；切世界重置冷却，禁用清空意图，启用重置冷却 |
| `ConfigFile` | GUI 异步写盘与退出写盘可能争抢同一个 `.tmp`；`write()` 实例级同步。静态 `SimpleDateFormat` 非线程安全，改为不可变 `DateTimeFormatter` + `LocalDate` |
| `FriendManager` | 脚本回调可能在后台线程改名单，渲染线程同时读；名单改 `CopyOnWriteArrayList`，增删、加载、落盘统一同步 |
| `Stuck` | 旧别名 `stasis` 与独立模块 `Stasis` 冲突；删除多余别名。两个移动事件入口补玩家/世界判空，避免切世界瞬间写空玩家 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 372 / 372，0 重复注册，0 重复 import |
| 别名审计 | 407 个别名 0 冲突；修复 `stasis` 双占用 |
| 监听器审计 | 0 未赋值 Listener |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒运行无 SIGILL、无 `com.alan.clients` 未捕获异常、0 `[Event]` 报错；OptiFine 缺纹理/shader 提示为既有环境噪声 |
| 安装包 | `AxtroxxClient-B11.9.jar`，md5 `43509cab16fc22be16879c4ee22697c5` 与 build jar 一致，jar 内 `VERSION=B11.9`，zip 完整性通过，旧 B11.8 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致；安装脚本语法检查通过 |

### 风险（含未验证项）

- **未实机验证**：Nuker 运行中禁用、切世界后的三类 ESP/投影、好友脚本并发写名单；需要进服操作确认。
- 好友名单改用快照容器后读取无锁，但后台写入会复制底层数组，极高频脚本增删仍可能产生分配开销。
- 启动回归只覆盖到客户端运行与退出，不覆盖服务器网络行为。

## B11.8 — PerspectiveSwap / HealthWarn / BetterTitle + 渲染热路径优化

### 新增模块

| 模块 | 分类 | 行为 |
|---|---|---|
| `PerspectiveSwap` | Render | 锁定第一/第三人物视角；挥动或攻击时临时回第一人称；关闭恢复原视角 |
| `HealthWarn` | Player | 血量首次低于阈值时通知一次，回血后重置；阈值/时长可调 |
| `BetterTitle` | Render | 自定义 Title/Subtitle 淡入/停留/淡出与去色；HUD 调用回主线程 |

参考 FDPClient，独立重写，不引入 Mixin/新资源。

### 渲染性能优化

| 位置 | 优化 |
|---|---|
| `RenderUtil.drawBoundingBox` | 原每框 48 次 `new Vec3`；新增坐标重载，直接减视点坐标写 GL 顶点，调用方也不必创建 AABB |
| `OreESP` | 扫描改用 `MutableBlockPos`，只对命中矿物复制坐标；跳过未加载区块；填充盒改坐标参数，去每框 AABB |
| `BarrierESP` | 全量扫描改 2ms/tick 时间片；MutableBlockPos；跳过未加载区块；绘制改坐标重载 |
| `TargetCircle` | 预计算 64 点 sin/cos，去掉每帧 128 次三角函数 |
| `Interface` | ArrayList 布局游标从 `Vector2f` 改 float，去每帧一个对象 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 372 / 372，0 重复注册，0 重复 import |
| 别名审计 | 372 个注册别名 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B11.8.jar`，md5 `880f79d0867edfe3575bffdd9f9624bf` 与 build jar 一致，jar 内 `VERSION=B11.8`，旧 B11.7 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：三个新模块的游戏内行为；BetterTitle 在快速连续 Title 包下的主线程排队顺序。
- 渲染优化保持原顶点顺序与 GL 状态，静态检查+启动回归通过，但 ESP 框体观感未实机比对。
- BarrierESP 大半径完整扫描可能跨多个 tick，结果更新延迟增加，但单帧尖峰降低。

## B11.7 — 现有模块增强与边界修正

| 模块 | 变更 |
|---|---|
| `ServerInfo` | 新增 Brand 显示，可拼出 `地址 \| Ping \| 服务端品牌` |
| `DeathNotify` | 新增 Sound 提示音；移除每 tick HashSet 分配，改用 lastSeen tick 清理离场实体 |
| `AntiDebuff` | 新增 Blindness/Nausea/Slowness 单效果模式；Remove Existing 也按当前模式清理 |
| `ResourcePackSpoof` | 新增 Failed 模式，发送 `FAILED_DOWNLOAD` |
| `SpinBot` | 切世界重置 lastFrame，避免长暂停后下一帧突然转一大角度 |
| `BarrierESP` | 扫描前检查 `isBlockLoaded`，避免边界方块触发区块加载 |
| `AirStuck` | 禁用时按脚下实际方块恢复 onGround，不再留下伪造着地状态 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 369 / 369，0 重复注册，0 重复 import |
| 别名审计 | 369 个注册别名 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B11.7.jar`，md5 `d32f251fdb0ed43db1addcd48aa040f6` 与 build jar 一致，jar 内 `VERSION=B11.7`，旧 B11.6 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：新增选项与边界修正；AirStuck 的 onGround 恢复是脚下方块近似判断。
- AntiDebuff 单效果模式只影响客户端药水状态，不修改服务端效果。

## B11.6 — TargetCircle / NoFog / ResourcePackSpoof Declined

| 模块 | 变更 |
|---|---|
| `TargetCircle`（新增） | 在 KillAura 当前目标脚下绘制 64 段圆环，Radius/Through Walls/Color 可调 |
| `NoFog`（新增） | Render3D 关闭 GL 雾效，记录原状态；禁用时恢复，主菜单无 GL 上下文时跳过 |
| `ResourcePackSpoof` | 新增 Declined 模式，发送 `DECLINED` 状态而不是取消或伪装成功 |

### 实现依据

- TargetCircle 复用 KillAura 的 `jE` 目标字段，按 partialTicks 插值，使用视点坐标偏移，不每帧创建集合。
- NoFog 只改本地 GL 状态，不发包；渲染事件触发时具备 GL 上下文。
- Declined 使用原版 `C19PacketResourcePackStatus.Action.DECLINED`，默认仍为 Spoof。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 369 / 369，0 重复注册，0 重复 import |
| 别名审计 | 369 个注册别名 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B11.6.jar`，md5 `4268bf1120ba08cd4483e5c819ed36bd` 与 build jar 一致，jar 内 `VERSION=B11.6`，旧 B11.5 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：TargetCircle 目标切换/位置插值、NoFog 在不同维度的 GL 状态、Declined 资源包流程。
- NoFog 与其他改雾/ shader 模块同时开启可能互相覆盖。

## B11.5 — ArrowDodger / FOVChanger / BarrierESP

| 模块 | 分类 | 行为 |
|---|---|---|
| `ArrowDodger` | Combat | 扫描接近中的 EntityArrow，PreUpdate 记录意图，MoveInputEvent 侧跳/起跳；Range/Cooldown 可调 |
| `FOVChanger` | Render | 常驻 FOV，禁用时恢复原值；与 Zoom 同时开启会争用 fovSetting |
| `BarrierESP` | Render | 每秒扫描附近屏障方块并画透视框；Range/Through Walls/Color 可调，最多 4096 个位置 |

### 实现依据

- ArrowDodger 用“箭→玩家”向量与箭速度点积判断是否接近，避免把离去的箭当成威胁；扫描用普通 for 循环，不每 tick 创建 Stream/List。
- FOVChanger 只改客户端 `GameSettings.fovSetting`，不发包。
- BarrierESP 复用现有 GL 状态保存/恢复与 `RenderUtil.drawBoundingBox`，切世界/禁用清空结果。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 367 / 367，0 重复注册，0 重复 import |
| 别名审计 | 367 个注册别名 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B11.5.jar`，md5 `5da0cf188740d7058ff2cfc3cf5a4261` 与 build jar 一致，jar 内 `VERSION=B11.5`，旧 B11.4 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：ArrowDodger 来袭方向/时机、FOVChanger 与 Zoom 冲突、BarrierESP 扫描耗时和框体观感。
- BarrierESP 大半径扫描可能加载边界区块；默认 16，最大 32，建议低配机保持默认。

## B11.4 — AntiAchievement / ClientSpoofer Vanilla / ResourcePackSpoof Cancel

| 模块 | 变更 |
|---|---|
| `AntiAchievement`（新增） | 从 S37 统计包移除成就项，保留普通统计；不可变 Map 时安全跳过 |
| `ClientSpoofer` | 新增 Vanilla 模式，只改写 `MC|Brand`，不拦截其他自定义频道；Brand 字符串可调 |
| `ResourcePackSpoof` | 新增 Cancel 模式（只取消资源包请求，不伪造加载成功）与 Notifications 开关 |
| `AutoRespawn` | PreUpdate 入口补 `thePlayer/theWorld` 判空，切世界瞬间不再 NPE |

### 实现依据

- `javap` 确认 `S37PacketStatistics.func_148974_c()` 返回可变 Map，成就判定为 `StatBase.isAchievement()`。
- Vanilla 模式只处理频道名精确等于 `MC|Brand` 的 C17 包，其他插件/模组载荷原样放行。
- ResourcePackSpoof 默认仍为 Spoof，旧配置行为不变；Cancel 为新增选项。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 364 / 364，0 重复注册，0 重复 import |
| 别名审计 | 364 个注册别名 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B11.4.jar`，md5 `b40cc4456cff5a61ac8214f32766a68f` 与 build jar 一致，jar 内 `VERSION=B11.4`，旧 B11.3 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：AntiAchievement 在各服务器的统计包表现、Vanilla 品牌伪装、Cancel 模式资源包拒绝流程。
- AntiAchievement 会阻止客户端解锁/显示成就，但不会修改服务端成就记录。

## B11.3 — 信息 HUD 与命中音效

| 模块 | 分类 | 行为 |
|---|---|---|
| `ServerInfo` | Render | 显示服务器地址/自身 Ping，1 秒刷新；单人游戏显示 Singleplayer |
| `PlayTime` | Render | 当前世界会话时长 HH:mm:ss，切世界/重新启用归零 |
| `HitSound` | Player | 攻击命中播放 Orb/Pling/Anvil/Click 原版音效，音量/音高可调 |

均为本地读取/原版音效，不新增网络请求或外部资源。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 363 / 363，0 重复注册，0 重复 import |
| 别名审计 | 363 个注册别名 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B11.3.jar`，md5 `e8d54b2a796beb5c74369bdcde2b7b4e` 与 build jar 一致，jar 内 `VERSION=B11.3`，旧 B11.2 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：三个模块的游戏内显示/音效；HitSound 依赖客户端成功收到攻击事件。
- ServerInfo 的 Ping 在部分服务器/代理环境下可能为 0 或缺失。

## B11.2 — OpenAugustus 参考更新：FakeCoordinates / DeathNotify / AirStuck

| 模块 | 分类 | 行为 |
|---|---|---|
| `FakeCoordinates` | Render | 可拖动 HUD 假坐标；随机范围/刷新间隔可调，关闭 Randomize 后显示真实坐标；只改显示，不改真实位置/发包 |
| `DeathNotify` | Player | 附近玩家血量 >0→0 时通知一次；Range/Cooldown/Chat 可调，实体离场/切服自动清理状态 |
| `AirStuck` | Movement | PreMotion 钉住垂直速度，可冻结 X/Z、伪造 onGround；高优先级执行，无需额外发包 |

### 实现依据

- FakeCoordinates 复用 DragValue 与现有 HUD 字体，随机数用 ThreadLocalRandom，避免每帧 Random 分配。
- DeathNotify 参考 BeverageNotify 的 DeadPlayers/NotifyDelay 思路，但用血量跃迁检测，不依赖服务器死亡包。
- AirStuck 使用 PreMotionEvent.setOnGround，事件发生在原版移动包构造前；不猜混淆字段。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 360 / 360，0 重复注册，0 重复 import |
| 别名审计 | 360 个注册别名 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B11.2.jar`，md5 `eab52ea54fc93572e77556c653c3b5b9` 与 build jar 一致，jar 内 `VERSION=B11.2`，旧 B11.1 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：三个模块的游戏内行为；AirStuck 可能被服务端判定为飞行/异常着地。
- FakeCoordinates 只影响本地 HUD，不改变服务端收到的坐标。
- DeathNotify 只检测客户端可见玩家；服务器未发送实体或血量时不会通知。

## B11.1 — OpenAugustus 参考更新：NoWeb / Parkour / SpinBot

新增 3 个不依赖 Mixin/渲染注入点的模块，均独立重写。

| 模块 | 分类 | 行为 |
|---|---|---|
| `NoWeb` | Movement | PreUpdate 保存蛛网内水平速度，StrafeEvent 在 `moveFlying` 前按 Strength 恢复；只改 X/Z，不碰垂直重力 |
| `Parkour` | Movement | 主线程检查前方脚下是否为空气，边缘自动跳；可要求冲刺，可调 Look Ahead |
| `SpinBot` | Render | 按时间 delta 旋转本地 `rotationYawHead`，可调速度/方向；不改服务端朝向与移动方向 |

### 实现依据

- `javap` 确认 `EntityPlayerSP.onUpdate` 先派发 PreUpdate，再进入原版更新；`Entity.moveFlying` 内派发 StrafeEvent，因此 NoWeb 能在蛛网减速后、移动施加前恢复，不会晚一 tick。
- Parkour 只做一次前方脚下方块查询，不扫描地形；PreMotion 在主线程，`jump()` 无跨线程问题。
- SpinBot 使用 `get/setRotationYawHead`，不猜混淆字段；关闭时恢复身体朝向。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 357 / 357，0 重复注册，0 重复 import |
| 别名审计 | 357 个注册别名 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B11.1.jar`，md5 `bd42f3d721e95f26eb8be990f9b87a4f` 与 build jar 一致，jar 内 `VERSION=B11.1`，旧 B11.0 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：NoWeb 在不同服务端/材质边缘的行为、Parkour 边缘判定、SpinBot 模型观感。
- SpinBot 只旋转头部模型；若服务端严格校验头部朝向，可能被反作弊视为异常（未验证）。
- NoWeb Strength=100 表示完全恢复 PreUpdate 水平速度；低值用于部分抵消。

## B11.0 — OpenAugustus 参考更新：MidClick AutoUnfriend

### 仓库检查结论

`yxzeroo/openaugustus` 是 Augustus 的反混淆/恢复源码工程（237 个模块，Windows JDK8+17 构建）。
源码位于 `/Users/limitless/Desktop/MinecraftClient/Augustus/openaugustus`（链接到已有完整副本 `OpenAugustus-main`，
避免重复占用 650MB；直连 GitHub/codeload 与代理下载均因网络超时中止）。
Axtroxx 此前已移植 MidClick / VClip / StorageESP / KillAura-Augustus；其余大量模块要么与现有功能重复，
要么依赖 Mixin/实体渲染/自定义 GUI 注入点（当前 Forge 补丁不具备）。本轮选取可独立重写的
MidClick AutoUnfriend 行为，不整文件复制。

### 更新项

| 项 | 处理 |
|---|---|
| MidClick AutoUnfriend | 新增开关，默认 **false**；每 5 秒读取当前服务器 Tab 玩家列表，移除不在线的好友 |
| 通知开关 | 新增 Notifications（默认 true），控制添加/移除好友与批量清理的聊天提示 |
| 并发保护 | Tab 列表由 Netty 线程更新；主线程快照遇 `ConcurrentModificationException` 时跳过本周期 |
| 生命周期 | 启用/禁用/切世界重置 5 秒计时，避免刚进服 Tab 未填满就误删好友 |
| 名单持久化 | 继续走 `FriendManager.j/k`，每次删除写 `social.txt` |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 354 / 354，0 重复注册，0 重复 import（未新增模块） |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B11.0.jar`，md5 `5194acab1dc192c174b0d72f900aeea2` 与 build jar 一致，jar 内 `VERSION=B11.0`，旧 B10.9 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：AutoUnfriend 的 Tab 列表时序与批量删除行为；默认关闭，开启前建议备份 `social.txt`。
- AutoUnfriend 会**永久删除**不在当前服务器的好友（写回 social.txt），不是临时隐藏。
- 参考源码为恢复/反混淆代码，仅借鉴逻辑并独立重写，未复制其加密/混淆实现。

## B10.9 — 视觉优化：真实文字阴影 / 字体热路径

### 优化项

**1. Modern 水印/ArrayList 的 Drop Shadow 开关此前完全无效**

`FontRenderer.a(String,...)` 与 `b(String,...)` 内部都委托同一个无阴影方法，开关只是换了个别名。
现改为真实绘制：先画半透明黑字（偏移 0.7px，alpha 0x60），再画主题色正文；
Tag 同步带阴影，关闭开关时只画正文。默认开启，低对比背景上更清晰。

**2. 字体绘制/测宽去掉正则与字符数组分配**

`FontRenderer` 每条文本原先执行：
- `String.replaceAll("§l", "")`（正则编译/分配）
- `String.toCharArray()`（每条 HUD 字符串一次分配）

现改为：无 `§l` 时直接用原串，有时用 literal `String.replace`；绘制循环改 `charAt`。
HUD 每帧几十条文本，减少持续 GC，不影响字形/颜色/宽度。

**3. 删除 ModernInterface 重复的空文本绘制**

水印区域有一行重复 `medium18Font.b("", ...)`，删除重复调用。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 354 / 354，0 重复注册，0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.9.jar`，md5 `1fa2a562ce276f02310000ee5b874d91` 与 build jar 一致，jar 内 `VERSION=B10.9`，旧 B10.8 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：Modern HUD 阴影观感（只能验证到主菜单）；建议进服切 Drop Shadow 开关确认。
- 字体热路径优化保持原字形/颜色语义，静态检查 + 启动回归通过。

## B10.8 — 事件与入口死代码清理

### 清理内容

| 项 | 判断依据 | 处理 |
|---|---|---|
| `InputStateEvent` | 源码 `new` 为 0、补丁 jar 类引用为 false、无其他源码引用 | 删除事件类 |
| `LimitedRender2DEvent` | 同上 | 删除事件类 |
| `AlphaEvent` + `AxtroxxClickGUI.onAlpha/getOnAlpha` | 事件从不实例化（源码/jar 均 0），监听器永久不触发 | 删除事件、监听器、getter |
| `Client.reload()` | 全项目无调用方 | 删除 |
| `Client.executor` / `getExecutor()` | 无调用方，构造时白建一条守护线程 | 删除字段/getter/初始化/导入 |
| `EventBus.getCallSiteMap()` / `getListenerCache()` | 调试 getter，无调用方 | 删除 |

保留 `SyncCurrentItemEvent`：虽然 Java 中无 `new`，但补丁 jar 实际会派发它（`jar_ref=true`）。

### 计数变化

| 项 | 前 | 后 |
|---|---|---|
| 注册模块 | 354 | 354（不变） |
| Java 文件 | 1567 | **1564**（删 3 个事件类） |

被移出的事件在 `/tmp/axtroxx-removed-modules/batch4/`。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 354 / 354，0 重复注册，0 重复 import |
| 死入口引用 | 删除项 grep 0 外部引用 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒启动到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.8.jar`，md5 `f0a6d286ad90864b8f6e988b508897d0` 与 build jar 一致，jar 内 `VERSION=B10.8`，旧 B10.7 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：删除项均为不可达事件/死入口，理论零影响。
- `Client.executor` 删除后若外部代码通过公开 getter 访问会编译失败——全项目无引用。

## B10.7 — 死方法清理 / 文档计数校正

### 清理内容

| 项 | 说明 |
|---|---|
| `Client.a()`（反射扫包批量注册） | 无任何调用方（补丁版 Minecraft 只调 `init()`/`b()`），会通过反射实例化全部 Module/Component/Command；删除，防止未来误用造成双注册 |
| `EventBus.handle(...)` | 调试用反射遍历方法（含 println），无调用方，删除 |
| Client 未用导入 | ReflectionUtil / Modifier / Component / Command / SecurityFeature / InvocationTargetException |
| HANDOFF 残留数字 | “898 个模块注册”“898 个注册” 两处更新为 354，并注明移植版已合并为单模块 + 选项 |

语言文件复查：B10.5/B10.6 删除的变体与死类均使用纯文本别名，无新增死键（逐键 grep 验证 0 残留）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 354 / 354，0 重复注册，0 重复 import |
| 死方法引用 | `Client.a()` / `EventBus.handle` grep 0 引用 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.7.jar`，md5 `eeebc17b9f20b2ff58f2f11b17d34b22` 与 build jar 一致，jar 内 `VERSION=B10.7`，旧 B10.6 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- `Client.a()` 删除后，若存在外部脚本/第三方代码反射调用该方法，会编译期即失效——全项目 grep 无引用，判定为死代码。
- **未实机验证**：删除均为不可达路径，理论零影响。

## B10.6 — 合并后死代码清理

### 清理内容

B10.3/B10.5 去重后遗留的死代码，用迭代式扫描定位（**未注册 + 只被死代码引用**的整链）：

| 类别 | 数量 | 说明 |
|---|---|---|
| 无子类的 `abstract *Base` | 27 | AimAssistBase/CriticalsBase/VelocityBase/SpeedBase/FlightBase/NoFallBase/TimerBase 等，变体删除后失去全部实现类 |
| Mimic 子系统 | 3 | `Mimic` + `ClickerMimic` + `RotationsMimic`（B10.5 时因互相引用暂留，本轮整链确认无人使用） |
| 孤儿移植 Mode | 8 | DamageFlight/LagFlight/BlinkNoSlow/BreakBlockPhase/ElytraNoFall/AutoJumpTower/SnapTower/TimerTower（仅被已删变体引用） |
| 其他 | 1 | `TargetInfoModeWrapper`（仅被已删 TargetHUD 变体引用） |

合计删除 **39 个 Java 文件**；`modules/impl` 下所有注册模块均有源文件且被引用。

### 计数变化

| 项 | 前 | 后 |
|---|---|---|
| 注册模块 | 354 | 354（不变） |
| Java 文件 | 1606 | **1567** |
| 别名冲突 / 重复注册 | 0 / 0 | 0 / 0 |

被移出的文件在 `/tmp/axtroxx-removed-modules/batch3/`。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 354 / 354，0 重复注册，0 重复 import |
| 死代码扫描 | 迭代 3 轮至稳定，剩余 0 个「未注册且只被死代码引用」的类 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.6.jar`，md5 `ab3ee16982f21e8a16963a2ffd64b006` 与 build jar 一致，jar 内 `VERSION=B10.6`，旧 B10.5 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：删除的 Mimic 子系统与孤儿 Mode 在游戏内本就不可达（未注册），理论零影响。
- 若以后要恢复某个被删变体，可从 `/tmp/axtroxx-removed-modules/`（batch2/batch3）找回源码，但需自行处理注册。

## B10.5 — 第二批去重：57 个移植簇合并

延续 B10.3 的去重。全项目按 `*Base.java` 扫描出 **57 个移植簇**（每簇 7~8 个仅构造参数不同的
9~22 行子类，如 `AimAssistZen/Vape/…`），按以下规则收敛：

| 情况 | 簇数 | 处理 | 模块数变化 |
|---|---|---|---|
| 已有同名原生实现（Criticals/Velocity/HitBox/Reach/Flight/LongJump/NoJumpDelay/NoSlow/Speed/Sprint/Step/TargetStrafe/AntiAFK/AntiVoid/AutoTool/Blink/FastBreak/FastUse/NoFall） | 19 | 删除 8 个变体，保留原生 | -151 |
| 无原生实现，且合并名与其他原生功能重复（AimAssist/AutoClicker/KeepSprint/WTap/SafeWalk/FastPlace/GhostHand/Timer） | 8 | 变体与合并模块都不保留，保留已有原生 | -62 |
| 无原生实现的情报/杂项簇 | 30 | 删除 8 个变体，新建 1 个合并模块（默认参数取自 Zen） | -210 +30 |
| 存在厚实现，不动 | 4（KillAura / Disabler / AntiDebuff / Scaffold） | 保持原样 | 0 |

新增 30 个合并模块（默认参数取自 Zen，差异均已是模块内 Value）：
AntiFireball、AntiKnockback、AutoBlock、AutoProjectiles、BackTrack、BedBreaker、BowAimbot、
FakeLag、HitSelect、Eagle、FastFall、HighJump、InvMove、NoPush、AntiFML、AutoLog、AutoArmor、
AutoBuff、AutoFish、AutoHeal、AutoHotbar、AutoPearl、AutoSoup、AutoSwap、AutoTotem、ChestAura、
ChestStealer、InvManager、NoHitDelay、Refill。

### 计数变化

| 项 | 前 | 后 |
|---|---|---|
| 注册模块 | 779 | **354**（-455 变体，+30 合并；被删 8 个重复功能未新建） |
| Java 文件 | 2031 | **1606**（移出 463，新增 38，回滚 8 个重复新建） |
| 别名冲突 | 0 | 0（354 个注册全部唯一） |

被移出的变体在 `/tmp/axtroxx-removed-modules/batch2/`（455 个变体 + 8 个重复新建模块）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 354 / 354，0 重复注册，0 重复 import |
| 别名审计 | 354 个注册，别名 0 冲突；所有注册均有对应源文件 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.5.jar`，md5 `06a2e320185a5d7712909920caf179eb` 与 build jar 一致，jar 内 `VERSION=B10.5`，旧 B10.4 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：30 个合并模块的默认参数（取自各簇 Zen 变体）在具体反作弊环境下的表现。
- 旧配置中 455 个变体键失效，相关键位需重设；合并模块首次加载使用 Zen 默认值。
- KillAura / Disabler / AntiDebuff / Scaffold 四个簇仍有 7~8 个厚实现变体，未合并。
- 清理过程中曾误删 7 个同名原生注册（AimAssist 等），已补回并通过最终审计（354/354）。

## B10.4 — 死键清理 / 聊天调试噪声

### 修复项（3 类）

**1. 语言文件 22 个 `module.*` 死键清理**

删除的键逐个 `grep -F` 验证源码 0 引用，覆盖已不存在的模块
（Trap/KillAura 旧键/NewTeleportAura/NoPitchLimit/ProximityVoiceChat/RichPresence/
FlagDetector/PerformanceGraph/OffscreenESP/旧 Radar/SniperOverlay/TickBase/PolarDetector/TNTtimer）。
8 个语言文件同步删除（en_US/zh_ZH 各 22 条，其余 6~17 条）。

`category.*`、`ui.*`、`command.*` 等键大量经 `Category.getName()` / UI 拼接动态引用，
**未动**。

**2. 聊天控制台重复输出**

`ChatUtil.print` 在每条客户端聊天消息时同时 `System.out.println`（游戏内+控制台各一份），
删除控制台输出，只保留游戏内消息。

**3. ClickerMimic 调试刷屏**

每次记录攻击间隔都发一条 `"Recorded … von …"`（德文残留），已删除；录制逻辑不变。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 779 / 779，0 重复注册，0 重复 import（未变） |
| 死键验证 | 22 个删除键逐个 grep，源码引用数均为 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.4.jar`，md5 `3d227803bcac0dc8368a2cab171207fe` 与 build jar 一致，jar 内 `VERSION=B10.4`，旧 B10.3 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：切换语言后各界面不出现原始键名（删除键均 0 引用，理论无影响）。
- 被删控制台输出此前可能被脚本/外部工具读取，现仅剩游戏内聊天。

## B10.3 — 模块去重合并：15 簇变体 → 15 个模块

### 背景

此前按「客户端 × 功能」批量移植，同一功能生成 7~8 个模块，仅颜色/常量不同（如 8 个 Chams、
8 个 Watermark），注册数被虚增到 898。按要求删除重复模块、把差异合并成选项。

### 合并表（每簇 7~8 个变体 → 1 个模块）

| 合并后模块 | 合并前 | 保留为选项的差异 |
|---|---|---|
| `Chams` | 8 | Color / Expand / Through Walls |
| `Watermark` | 8 | Label（8 个客户端标签）/ Color |
| `Tracers` | 8 + 旧 Tracers | Players / Invisibles / Width / Color / **Gradient**（旧版主题双色按距离渐变并入） |
| `ESP Box` | 8 | Expand / Players / Invisibles / Mobs / Animals / Color |
| `Keystrokes - Styled` | 8 | Style（Keycap/Outline/Flat）/ Color；原 `KeyStrokes` 模块保留 |
| `Target HUD` | 8 | Style（Minimal/Bar/Rounded）/ Color |
| `Radar` | 7 | Style（Circle/Square）/ Color；`Radar - Raven` 保留（独立实现） |
| `Bed ESP` | 8 | Color |
| `Item ESP` | 8 | Color |
| `Chest ESP Box` | 8 | Color |
| `Trajectories` | 8 | Color |
| `Block Overlay` | 8 | Color / Alpha / Through Walls |
| `Armor HUD` | 8 | Style（Vertical/Horizontal）/ Color |
| `Potion HUD` | 8 | Style（List/Compact）/ Color |
| `XRay Ores` | 8 | Range / 矿物开关 / Tracers；`OreESP` 的方块 ID XRay 保留 |
| `Nametags - Styled` | 8 | ShowHealth / Scale；Rise 原生 `NameTags` 保留 |
| `Indicators` | 8 | ShowArmor |

**ChestESP 说明**：合并时发现 `ChestESP` 原有一个 BLOOM 发光实现（非方框），已从 B10.2 编译产物
反汇编重建恢复，原样保留；批量框版本改名 `Chest ESP Box`。

### 删除的死代码（未注册，无功能）

`Data`、`NoPitchLimit`、`ProximityVoiceChat`、`OldWTap`、`LegacyBreaker`、`LegacyManager`、`OldBreaker`。
（`Mimic` 仍被 `RotationsMimic` 引用，保留。）

### 计数变化

| 项 | 前 | 后 |
|---|---|---|
| 注册模块 | 898 | **779**（-135 变体，+16 合并模块） |
| Java 文件 | 2157 | **2031**（移出 143，新增 17） |
| 别名冲突 | 0 | 0（779 个注册全部唯一） |

被移出的源码文件暂存 `/tmp/axtroxx-removed-modules/`（含 135 个变体、7 个死文件、旧 Tracers 与 B10.2 包）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 779 / 779，0 重复注册，0 重复 import |
| 别名审计 | 主别名与全部别名 0 冲突 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.3.jar`，md5 `cfbbd6994a6e37aa417ccd0aa35cef19` 与 build jar 一致，jar 内 `VERSION=B10.3`，旧 B10.2 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- 旧配置（latest.json）里的变体键（如 `Chams - Zen`）会被忽略，对应模块回落合并版默认值；被删模块若绑过键位，键位失效需重设。
- 合并模块的选项是各变体差异的并集，个别「客户端专属样式+颜色」组合需手动选择，默认值取 Zen 配色。
- **未实机验证**：16 个合并模块的渲染/开关行为；尤其 ChestESP 恢复版（BLOOM 发光）按 B10.2 字节码重建，需进服确认与旧版一致。
- 被移出的变体源码在 `/tmp`，重启后可能清理；如需长期保留请自行备份。

## B10.2 — Keystrokes 空列表 / 药水信息缓存

### 修复项（2 类）

**1. KeyStrokes 默认不渲染（真 bug）**

`KeyStrokeList`（前进/后退/左右/Space 键位）只在「界面打开且 Space 选项变化」时才被创建，
字段初始是空 `ArrayList`——模块默认开启时什么都不画，直到用户进设置切一次 Space 开关。

- 改为：列表为空或 Space 开关变化时重建；开关切换立即生效（不再要求界面打开）。
- 尺寸常量 `Vector2d(72,72)` 提为静态字段，去掉每帧一次分配。

**2. ModernInterface 药水信息每帧重算（性能）**

默认 Modern 皮肤每帧对每个激活药水执行 `I18n.format` + 罗马数字 + `Potion.getDurationString`
+ `String[]` 数组 + `HashMap`，且 glow 分支与普通分支各做一遍。

- 改为 500ms 缓存（名称/时长/`PotionEffect` 三元组，两个绘制分支共用）；排序仍按当前
  字体宽度每帧进行。倒计时文本最多滞后 0.5 秒显示。

### 已核验、未改动

- 药水缓存与排序只在渲染线程访问，无并发问题。
- `FPSCounter` / `CPSCounter` / `MemoryWizClient` 的文本刷新已按「数值变化 / 500ms」节流，未动。
- 其余常驻 HUD 的每帧 `Vector2d`/`Color` 分配为个位数对象，量级可忽略，未做侵入式改动。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898，0 重复注册，0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.2.jar`，md5 `9f4e47c54f296f7969b8414297840ef5` 与 build jar 一致，jar 内 `VERSION=B10.2`，旧 B10.1 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：KeyStrokes 默认即可显示；药水 HUD 倒计时 0.5 秒的显示滞后。
- 药水列表在 500ms 窗口内新增/消失会等到下次刷新才反映（最多 0.5 秒）。

## B10.1 — 语言切换并发重建 / PlayerNotifier 线程与重复通知

### 修复项（2 类）

**1. 切换语言时 GUI 在工作线程二次重建（真隐患）**

`Client.a(Locale)` 先同步调用 `standardClickGUI.oS()` / `dropdownGUI.om()` 重建界面，
随后又把同样的调用丢进共享工作线程再跑一遍：

- `oS()` 会 `clear()` + 填充 `moduleList`，GUI 打开时渲染线程正在遍历它 → CME 崩溃风险。
- `om()` 在界面打开时会调用 `initGui()`，属于在工作线程重建 Screen。

两者都是纯重复调用，删除异步版本，只保留同步重建。

**2. PlayerNotifier 三个问题**

| 问题 | 修改 |
|---|---|
| 实体表遍历丢在工作线程，与主线程实体增删并发 → CME（异常会杀掉工作线程） | 改为主线程执行；每 25 tick 一次、实体量小，无压力 |
| `notifyOnce` 下对已提醒玩家每 25 tick 打一条 "Didn't display" 调试聊天 | 删除该调试消息，提醒过直接跳过 |
| 已提醒玩家仍被重复 `add`，列表随停留时间无限增长；切世界不清空（实体对象泄漏） | 只在首次提醒时 add；新增 `WorldChangeEvent` 清空列表 |

顺带 `onEnable` 补 `thePlayer` 判空（主菜单开关模块时不再 NPE 被兜底吞掉）。

**3. AlertManager 告警改主线程**

告警要读 `NetHandler.playerInfoMap`（Netty 线程写）并拼聊天组件，原来跑在共享工作线程；
改为 `MainThreadUtil.run`，告警频率低，回主线程无感知。

### 已核验、未改动

- `AxtroxxClickGUI.initGui` 的后台块只改动画/组件字段，不碰 GL；改动会影响开启动画，保留。
- `AntiBotProfileLookup`（HTTP）、`SecurityFeatureManager`（10 秒系统检查）、`Debugger`（调试面板）、
  GUI 关闭写盘（纯文件 IO）留在工作线程，均不读写玩家/世界/GL。
- `ParticleComponent` 的后台任务无调用方（死代码）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898，0 重复注册，0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.1.jar`，md5 `04442fb743a9009262fae2c34d640d5e` 与 build jar 一致，jar 内 `VERSION=B10.1`，旧 B10.0 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：切换语言时 GUI 不再二次重建（原异步版可能本来就没生效，删除后行为应与同步版一致）。
- PlayerNotifier 的 `notifyOnce=false` 仍保持「每 25 tick 重复提醒」的原有行为，仅去掉重复 add。
- AlertManager 回主线程后告警延迟 ≤1 tick。

## B10.0 — Velocity/Disabler 缓冲并发化

版本进位到 B10.0（B9.9 → B10.0）。

### 修复项（1 类，7 个集合）

Velocity 与 Disabler 模块的“扣包缓冲”是普通 `ArrayList`/`HashSet`：`PacketReceiveEvent` 在
Netty 线程写入，flush 在 `PreUpdate`/`onDisable`（主线程）遍历 + clear。并发 `add` 与
`forEach`/`clear` 会抛 `ConcurrentModificationException`（被事件总线吞掉后该模块当 tick 失效）
或静默丢包（击退包没回放/回放一半）。

| 文件 | 字段 | 改为 |
|---|---|---|
| `GrimVelocity` | `heldPackets` | `ConcurrentLinkedQueue` |
| `GrimVelocity` | `placedBlocks` | `Collections.newSetFromMap(ConcurrentHashMap)` |
| `VulcanVelocity` | `heldPackets` | `ConcurrentLinkedQueue` |
| `WatchdogPredictionVelocity` | `heldPackets` | `ConcurrentLinkedQueue` |
| `WatchdogVelocity` | `heldPackets` | `ConcurrentLinkedQueue` |
| `DisablerLoftily` | `c03Buffer` / `s12Buffer` | `ConcurrentLinkedQueue` |

调用点兼容（`add` / `stream` / `forEach` / `clear` / `isEmpty`），无逻辑改动；
`WatchdogReduceVelocity` 原本已在所有访问点 `synchronized`，保持原样未动。

### 已核验、未改动

- 同类扫描复查：`AntiKnockbackBase` / `BackTrackBase` 已是 `ConcurrentLinkedQueue`；
  `Plugins.plugins` 是局部 `TreeSet`（仅在单次收包内使用）；`MurderMystery.announced`
  只在同一 Netty 线程的监听器内读写。
- `GrimPhase.packets` 的写入在 `PacketSendEvent`（正常都在主线程），且收发两端均在主线程，
  保留普通 `ArrayList`。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898，0 重复注册，0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B10.0.jar`，md5 `9bd0bb22e782c85b101d6da5860d76c6` 与 build jar 一致，jar 内 `VERSION=B10.0`，旧 B9.9 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：Velocity 各模式（Grim/Vulcan/Watchdog 系列）的扣包/回放时序在换用
  `ConcurrentLinkedQueue` 后与原来一致（并发场景下从「可能抛异常/丢包」变为「安全」）。
- `ConcurrentLinkedQueue.clear()` 与并发 `add` 相遇时，正在被清空的元素可能漏投递——
  与原实现的竞态窗口同类，但不再抛异常。

## B9.9 — 监听器重复注册 / 脚本模式切换

### 修复项（3 类）

**1. EventBus 注册去重（全局兜底）**

`b()` 每调用一次就为对象的每个 `@EventLink` 字段追加一条 `CallSite`，不去重。
同一对象重复注册会让监听器每帧/每 tick 执行 N 遍。

- `b()` 在锁内按 `(owner 实例, listener 实例)` 去重；其余仍为 copy-on-write 不可变快照。

**2. WatchdogJumpSprintHelper 重复注册（真 bug）**

`Scaffold.onEnable` 每次开启都会调 `helper.onEnable()`，而 helper 的 `unregister()`
只在「shouldRun 为 false」或「空中且 Scaffold 已关」时触发。站在地面反复开关 Scaffold，
`PreMotion` / `Jump` 监听器会不断叠加——+0.001 位移、`timer.dzD=0.5`、C03 发包全部执行多遍。

- helper 增加 `registered` 标记，`onEnable()` / `unregister()` 成对幂等。

**3. 脚本 setSetting 的模式切换绕过换绑**

`ScriptModule.setSetting` 对 `ModeValue` 直接 `co(name)`：模块启用中切换模式时，
旧模式监听器残留、新模式监听器不会注册（与 UI 的 `update()` 语义不一致）。

- 改为按名字解析 `Mode` 后调用 `update()`：先 unregister 旧模式、再注册新模式。

### 已核验、未改动

- 注册点复查：`ComponentManager.init` 仅一次；`ScriptScreen` 用 `azK` 防重复；
  `PlayerAPI/WorldAPI` 的 `globalBindings` 只创建一次；`ModuleManager`/`KeybindManager` 单次注册。
- `WorldChangeEvent` 派发点在 `EntityRenderer.updateRenderer`（渲染线程），
  53 个订阅者的 toggle 都在主线程，无需 `MainThreadUtil`。
- `SignatureCheck` 在 INITIALIZE 阶段由后台线程注册一次（EventBus 注册路径有锁，安全）。
- 全项目搜索 `Listener<Event>` / `Listener<CancellableEvent>` 等基类型声明：不存在
  （不会出现「按具体类派发漏掉基类型监听器」的静默失效）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898，0 重复注册，0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B9.9.jar`，md5 `2e3cf4ee6dc724190ad6b71a1dcabb3f` 与 build jar 一致，jar 内 `VERSION=B9.9`，旧 B9.8 jar 已移出包目录 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：反复开关 Scaffold（WatchdogJumpSprint 模式）后监听器不再叠加，需进服确认。
- EventBus 去重按 listener 实例比较；项目内不存在「一个 listener 实例挂多个字段」的写法，无副作用。
- 脚本模式切换改走 `update()` 后会执行旧模式 `onDisable` / 新模式 `onEnable`，与 UI 行为一致。

## B9.8 — 拖拽吸附死循环 / HUD 每帧分配 / GUI 写盘空指针

### 修复项（3 类）

**1. DragComponent 吸附循环可永久卡死渲染线程（真 bug）**

吸附步长 = 被拖元素尺寸 / 2。`DragValue.aHe` 每帧由 HUD 写入（例如 Chat 的高度来自动画值，
可从 0 开始）。步长为 0 时 `d4 += 0` 永不满足退出条件，渲染线程进入死循环——表现为拖拽某个
零高度/零宽度元素时游戏直接假死。

- 修复：`stepY` / `stepX` ≤ 0 时跳过该吸附线（`break` 出 switch，继续下一条）。

**2. Interface（ArrayList HUD）每帧分配（性能）**

每个活跃条目每帧 `new Vector2d` 两次（正常目标、离场目标），并调 2~3 次 `getElapsedTime()`。

- 改为原地修改 `targetPosition` 的 x/y；吸附分支不再引用赋值，改为复制数值，
  避免 `position` 与 `targetPosition` 变成同一对象后被原地更新污染。
- 每帧计时只读一次，作为 lerp 系数复用。
- 已 grep 全项目：`getTargetPosition()` / `setTargetPosition` 无外部调用方，改动无影响面。

**3. ClickGUI 关闭异步写盘的空指针（防御）**

三个 GUI 模块 `onDisable` 里直接 `getConfigfile().write()`。未走登录菜单时 `aHM` 为 null，
会在工作线程 NPE（线程池吞掉异常但不落盘）。

- 修复：先取局部变量判空再写。

### 已核验、未改动

- **退出保存配置已有**：`javap` 确认补丁版 `Minecraft.shutdownMinecraftApplet()` 与
  `displayCrashReport()` 都调用了 `Client.b()`（写 latest.json），无需再加 shutdown hook。
- **模块键位**：键盘走 `var1.getGuiScreen() == null`、鼠标走 `currentScreen == null`，
  聊天框/界面打开时不会误触发模块。
- **字体缓存**：`FontManager.a(size, weight)` 已按数值键缓存 `FontRenderer`，无每帧构造。
- **Shader 队列**：`ShaderRenderManager.b()` 在 `finally` 里清空队列，异常不会导致队列增长。
- `SyncCurrentItemEvent` 无派发点（死事件），未动。
- 其余浮点步进循环（RenderUtil / KillEffect / GhostHand / KillAura 等）步长均为常量或正值，
  无同类死循环。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898，0 重复注册，0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B9.8.jar`，md5 `03060c766fc1fcc133c2a9f472f83888` 与 build jar 一致，jar 内 `VERSION=B9.8`，旧 B9.7 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：拖拽吸附死循环修复需要实机在聊天框拖拽高度动画为 0 的 HUD 元素才能复现/确认。
- Interface 的 `targetPosition` 原地更新：项目内无跨帧引用该向量的代码（已 grep），若以后有移植代码
  缓存引用需注意。
- GUI 写盘判空仅为防 NPE；正常流程（登录菜单 → `tn()`）仍会落盘。

## B9.7 — 通知队列并发 / 聊天提示磁盘读取

### 修复项（2 类）

**1. NotificationComponent 通知队列并发（真隐患）**

`queue` 是 `EvictingList`（继承 `LinkedList`），读取在 `PreMotionEvent` 里（渲染线程，每 5 tick），
写入 `a(...)` 会被收包监听直接调用（Netty 线程，如 `HypixelAutoPlay` 的 Hypixel 队内通知）。
`LinkedList` 无任何同步，并发 `add`/`remove` 可能丢元素或让链表内部指针错乱。

- `a(...)` 改为：主线程直接写；非主线程 `addScheduledTask` 回主线程再写。
- 通知最多延后 1 tick 出现，语义不变。

**2. Chat 拼音提示每帧读盘（性能）**

聊天框打开且开启拼音 IME 时，原实现在 `Render2D` 每帧执行 3 次 `File.isFile()`
加一次目录 `listFiles` 查找 `*.dict.yaml`（60fps 持续磁盘 IO），且提示字符串每帧重建。

- 抽出 `pinyinDictMissing()`，结果缓存 30 秒；提示内容与显示条件不变。

### 已核验、未改动

- **ModeValue 模式切换**：UI 全部走 `update()`（内部 unregister/register）；
  两处 `co()` 运行时调用（`KillAura` watchdog fallback、`Scaffold.rayCast`）分别在 `onDisable`
  与纯 `SubMode` 上，`SubMode` 无 `@EventLink`，不会漏注册。
- **集合边界**：`BackTrackBase` 队列上限 2000；`ESPComponent` 按 tick 过期清理；
  `BlinkComponent` 通道表按 100ms 水位丢弃；`PacketQueueComponent` 用并发队列。均有界。
- **`Client.a()` 反射扫包注册**：仍为死代码（无调用方）。
- **`PacketUtil.receiveNoEvent` 在收包监听内重放**（`DisablerLoftily` repeatS32）：
  上游功能实现，S32 处理器主要更新事务计数，未按「跨线程写玩家状态」处理，保留。
- 渲染层其余模块/组件已无 `new File` / `listFiles` / `isFile` 调用。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898，0 重复注册，0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B9.7.jar`，md5 `4cb102a71ce3901c8a33c5b255c11342` 与 build jar 一致，jar 内 `VERSION=B9.7`，旧 B9.6 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：通知延后 1 tick 的观感（理论上不可感知）。
- 拼音提示 30 秒缓存：中途新放入词典文件后，提示最多 30 秒后才消失。
- `DisablerLoftily` repeatS32 在 Netty 线程重放 S32 的并发风险按既有功能保留，未改动。

## B9.6 — XRay 扫描分片 / objectMouseOver 空指针兜底

### 修复项（2 类）

**1. OreESP/XRay 全量扫描的帧尖峰（性能）**

原实现每 500ms 在一个 PreUpdate 里全量扫 `(2r+1)³`：默认 `distance=32` 是 27.5 万次
`getBlockState`，拉到 64 是 215 万次，低配机一次检查就是 10ms 级卡顿。

- 改为时间片增量扫描：每 tick 最多占用 2ms（`SCAN_SLICE_NANOS`），扫完再整体替换
  `orePositions`；扫描期间旧结果继续渲染，不会闪空。
- 禁用模块 / 清空（`w()`）时取消未完成的扫描；世界为 null 时中止。
- 总扫描工作量不变，只是把一次尖峰摊平到多个 tick。2ms/50ms tick ≈ 单核 4% 上限。
- **未实机验证**帧率改善幅度。

**2. objectMouseOver 空指针兜底（防御）**

`aEg.objectMouseOver` 在切世界/加入的瞬间可能为 null，以下站点原先直接解引用：

| 模块 | 修改 |
|---|---|
| `CubecraftBedrockDisabler` | PreUpdate 入口补 `thePlayer == null \|\| objectMouseOver == null` 直接返回 |
| `MiddleClickBotAntiBot` | 中键分支内补 `thePlayer == null \|\| objectMouseOver == null` |
| `KillAura` | 3 处 `curBlockDamageMP != 0 && objectMouseOver.typeOfHit` 补 `objectMouseOver != null` |

### 已核验、未改动

- **别名全量扫描**：945 个 `@ModuleInfo`，8 组重复键全部来自未注册的旧变体类
  （OldWTap / LegacyBreaker / OldBreaker / LegacyManager）或已注册模块的次级别名；
  活跃注册模块的主别名（配置 JSON 键）无冲突，898 个注册与基准一致。
- `Client.a()`（反射扫包批量注册）是死代码，未调用，不存在第二注册入口。
- `PacketQueueComponent` 进服前 10 tick 触发 `ConfigManager.tn()`（加载 `latest.json`）：
  与 Rise 原版行为一致，是上游有意的「进服恢复配置」，非 bug；本 fork 已改为主线程执行。
- `CapeComponent.loadTextures()` 遍历 `hb` 时 remove 有 CME 隐患，但 `hb` 在全项目中
  从未被写入（死功能），不可达，未改动。
- `getEntityByID` / `getPlayerInfo` / 其余 `rayTrace` 站点逐一复查：均已判空或不可空。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898，0 重复注册，0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B9.6.jar`，md5 `dfb66971798555c64105c520717a0c71` 与 build jar 一致，jar 内 `VERSION=B9.6`，旧 B9.5 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：XRay 分片扫描在实机中的帧率与刷新延迟（半径 64 时完整一轮可能跨 1~2 秒）。
- 分片期间玩家移动，新扫出的矿物按扫描起点定位；下一次 500ms 触发会重新取起点，位置误差不超过一个扫描周期。
- `objectMouseOver` 判空是防御性修改，正常游戏内该字段非空，不改任何既有行为。

## B9.5 — 线程收口：退出守护线程 / 投影与 HUD 主线程化 / 热路径与调试残留

本轮主题：把所有「关游戏后还会吊住 JVM」的线程收成守护线程，把渲染态从共享线程池搬回主线程，
清掉两个热路径的全量扫描和一批调试输出。

### 修复项（7 类）

**1. 进程退出：后台线程池全部改为守护线程（真 bug）**

`Minecraft 1.8.9` 退出不调用 `System.exit`（已用 `javap` 确认补丁版 `Main`/`Display` 无 exit/halt），
JVM 靠所有非守护线程结束才能退出。默认 `ThreadFactory` 产出的池线程是非守护且常驻的，
关掉游戏后 java 进程会一直挂着。

- 新增 `ThreadUtil.daemon(name)` 统一工厂；`ExecutorAccess.aMR`、`Translator`、`Test`、
  `PingSpoofComponent`、`MicrosoftLogin`、`ServerFinder`、`ChatImageManager.downloadExecutor`、
  `Client.executor` 全部换用。
- 常驻裸线程同样补 `setDaemon(true)`：`ProtectionManager` 巡检线程（`while(true)`+`sleep(1000)`）、
  `MhdBFVeaWB` hosts 轮询、`ProximityVoiceChat` 采音线程。Spotify poller / ReplayRecording 原本已是守护线程。

**2. ProjectionComponent：每帧后台任务改主线程同步（并发 + 队列）**

原实现每帧把投影任务丢进共享单线程池；GLU 输出写入静态 `ActiveRenderInfo.OBJECTCOORDS`，
和渲染线程的 `ProjectionComponent.point()` 共用同一个缓冲；矩阵读取也跨线程。
改为 Render2D 里同步计算快照并交换 `hL`。ESP 需要投影的实体是个位数到几十个，主线程耗时可忽略。

**3. Interface（ArrayList HUD）：跨线程写渲染状态**

PreUpdate 里把 `activeEntries/allEntries` 的维护丢进共享池执行——渲染线程同时在写同一条目的
`animationTime/position`，还会被池里的配置写盘任务堵住导致 HUD 滞后。改为主线程同步执行。
顺带把 `onRender2D` 里每个条目每帧重复的模式名比较提到循环外。

**4. DragComponent：每帧全量扫 898 个模块**

原来每帧 `getAll()`（复制 898 项）+ 每个模块一次 stream 过滤（内层再 stream anyMatch）。
改为脏标记缓存，模块开关/进服/配置加载时重建；内层 Optional 改为普通循环。

**5. Nuker：线程风暴 + 跨线程 swingItem + 空指针**

- 每次触发 `new Thread`（默认 150ms 一次；delay=0 时 20 次/秒），扫描可重叠；改为单守护工作线程串行执行，忙时跳过本次。
- `swingItem()` 原在工作线程直接改玩家动画状态，改走 `MainThreadUtil.run`。
- Teleport 模式 `rayTrace(999)` 未判空：对着天空/虚空按右键直接 NPE，已在派发前判空。
- PreMotion 坐标按值捕获后再进工作线程（事件对象会被复用）。

**6. PacketQueueComponent 热路径与调试输出**

- 每个出站包一次 `cT.stream().noneMatch` 分配，换成普通循环（先取列表快照）。
- 删除 ServerJoin 时向聊天框发 "s" 的调试残留。

**7. 其余调试残留（用户可见/日志噪声）**

- `VerusDamageNewFlight` 聊天发 "s"、`ClutchNoFall` 聊天发 "S"、`BlinkNoSlow` 每条挖掘包打印、
  `Breaker` 打印 `ticksExisted`——全部删除。
- `AxtroxxClickGUI.oS()` 的 "PRE RMC/RMC"、`DragComponent` catch 里的 "exception" 打印删除。

### 已核验、未改动

- 全项目收发包监听器再扫：`ChatUtil` 出口已自带主线程调度（旧轮实现），无需逐点包裹；
  MatrixFlight / Matrix2LongJump 的 toggle 已在 `MainThreadUtil.run` 内。
- S12 包对象的 `motionX/Y/Z` 赋值是改包对象本身（在服务端处理前），不是跨线程写玩家状态。
- `Client.b()`（配置写盘）只被 `reload()` 调用；GUI 关闭时的异步写盘保持原样（原子写已有）。
- ParticleComponent 的 `ci/cj` 无任何调用方（死代码，未动）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898，0 重复注册，0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| Java 文件数 | 2157（无新增/删除文件，仅改实现） |
| 安装包 | `AxtroxxClient-B9.5.jar`，md5 `08697b4430e4458387b289590cf2b78f` 与 build jar 一致，jar 内 `VERSION=B9.5`，旧 B9.4 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险（含未验证项）

- **未实机验证**：关闭游戏后进程是否立即退出。守护线程只保证不阻塞退出，需用户实际关窗确认。
- **未实机验证**：ProjectionComponent 改同步后 ESP 投影不再落后一帧；若个别 ESP 依赖旧延迟做平滑，视觉可能有 1 帧差异。
- **未实机验证**：Nuker 串行化后，上一次扫描未结束会跳过本次；`delay=0` 时实际频率取决于扫描耗时（原为线程并发重叠）。`world.getBlockState` 仍在工作线程读（沿袭原设计），世界切换中途读到半卸载区块的风险只做了 null 兜底。
- Interface 列表过滤排序回到主线程：每 tick 一次 898 项过滤+排序，预计 <0.5ms，未实机测帧率。
- DragComponent 缓存依赖 ModuleToggleEvent/ServerJoinEvent/ConfigLoadEvent；主菜单（未进服）开关模块时事件被总线门控拦下，缓存会在进服时刷新，主菜单不渲染 HUD，无影响。
- 守护线程被 JVM 退出直接终止：退出瞬间未完成的配置异步写盘会被打断，但写盘是 tmp+原子替换，旧配置不会被截断。

## B9.4 — 深度查修：事件总线并发 / 配置边界

本轮换到基础设施层：事件总线注册表、值类型的边界防护、配置加载容错。

### 修复项（3 类）

**1. 事件总线注册表并发（真隐患）**

`EventBus` 的 `callSiteMap` 是 `ConcurrentHashMap`，但**值**是普通 `ArrayList`。扫描发现 `Timer.java` 在 **PacketSendEvent（Netty 线程）** 里调 `this.toggle()`，会经 `superDisable` → 总线 `c()` 对同一个 ArrayList 做 `removeIf`，而主线程可能在 `b()` 里 `list.add` / `list.sort`。两者并发会抛 `ArrayIndexOutOfBounds` 或让监听器表错乱。

- 根因修复：`b()` / `c()` 改为在 `registryLock` 内"复制-替换"，列表一律存为 `Collections.unmodifiableList`；`populateListenerCache` 同样生成不可变快照。派发侧（`d(event)`）只读快照，任意线程安全。
- `Timer` 的 `toggle()` 改为 `MainThreadUtil.run(this::toggle)`，不再从 Netty 线程触发注册表修改。

**2. 数值越界（配置外部输入）**

`NumberValue` / `BoundsNumberValue` 此前没有 clamp：GUI 拖动会夹，但 `ConfigFile` 加载是直接写值。手改配置或旧版本配置写入越界值（如 `angle: 99999`）会进入运行时，算出异常旋转/速度。

- 新增 `NumberValue.clamp()` / `BoundsNumberValue.clamp()`，并**覆盖 `n(T)`** 让所有写入路径都夹紧。
- 修复途中触发的构造期 NPE：`Value` 构造器会回调 `n(default)`，那时子类 `min/max` 尚未赋值——`clamp` 已改为边界为 null 时直接返回原值（该 NPE 被 35 秒启动回归当场抓到并修复）。

**3. HUD 拖拽坐标（配置外部输入）**

`DragValue` 加载时直接写 `Vector2d`，NaN / Infinity / 1e308 会让 HUD 元素渲染到不可见处或让 GL 矩阵溢出。新增 `sanitizeDragCoord()`：非有限值或绝对值 > 1e5 时回落到旧坐标。

### 已核验、确认无问题

- `RegistryMap` 继承 `HashMap`，仅初始化期写入，运行时只读，无并发写风险。
- `getAll()` 每次分配新 `ArrayList`，但全项目仅 3 处调用且不在每 tick 路径；`get(String)` 只用于命令/脚本，无需优化。
- `ColorValue` 加载的 0~255 越界由 `Color(int…)` 构造器按位截断，不会抛异常。
- `EventBus.handle(...)`（含调试 `println`）无任何调用方，属死代码，未改动。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898，0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 40 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常、0 `[Event]` 报错 |
| 安装包 | `AxtroxxClient-B9.4.jar`，md5 `982d4bc9b97b9af3a5503949c6a642a9` 与 build jar 一致，jar 内 `VERSION=B9.4`，旧 B9.3 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 事件总线改为 copy-on-write 后，每次开关模块会多分配一到多个列表；模块开关不在每 tick 路径，开销可忽略。**未实机验证**高频开关（如连续点 100 次）是否仍零报错。
- 数值 clamp 会改变"手改配置写入越界值"的行为：越界值现在被夹到边界而非原样生效，属预期修正。
- 拖拽坐标超 1e5 会被回落；正常分辨率下 HUD 坐标远小于此阈值。

## B9.3 — PingFix 代价说明与本地化/按键复核

### 文档级修正（1 处）

| 模块 | 变更 |
|---|---|
| `PingFixSlinky` | 经 `javap` 确认 `NetHandlerPlayClient.handleKeepAlive` 只是用同一 key 回 C00，服务端靠这个回包续命并测延迟。因此**任何模式**只要能拦住 C00 都会被约 30s 的 keep-alive 超时踢线——这是功能固有代价，不是模式差异。已在描述与代码注释中如实写明，并保留与 Slinky 一致的默认 `Both` |

（中途一度把默认改成 `Outgoing`，推导后发现三种模式对服务端超时的结果相同，改默认值没有意义，已回退并改为补充说明。）

### 已核验、确认无问题

- 新增 8 个模块的别名都是纯文本（properties 无对应 key），`Localization.ce` 原样返回，切语言不会让配置键漂移。
- `ModuleInfo.keyBind` 默认 0，新增模块均未设置，不会抢占按键。
- 新增模块均未重写 `onEnable`，但 `onDisable` 已完整复位按键与状态，禁用后重新启用是干净的。
- 惰性求值的 `NumberValue` 边界（`edge_margin` 0~0.4、`max_hold_time` 0~20 等）均可到达，无死档位。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898（无新增），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常 |
| 安装包 | `AxtroxxClient-B9.3.jar`，md5 `d1918f73e1dd9c83bc3347c88415643b` 与 build jar 一致，jar 内 `VERSION=B9.3`，旧 B9.2 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- `PingFix` 开启期间**极可能被服务器踢线**，仅适合短时使用；已写入模块描述提醒。
- 本轮无逻辑改动，实机行为与 B9.2 相同（除描述文案）。

## B9.2 — Velocity 延迟衰减语义修正

### 修复项（1 处真 bug）

| 模块 | 问题 | 修复 |
|---|---|---|
| `VelocitySlinky`（reduce 模式 + reduce_delay>0） | 延迟分支只把 S12 存进 `pending`，**没有取消**该包。原版会先施加完整击退，几 tick 后 `onUpdate` 又把 motion 覆写成衰减值，表现为"先被完整打飞、再被瞬间拉回" | 延迟分支先 `setCancelled()`，到期后仅由 `onUpdate` 写一次衰减后的 motion；`onUpdate` 内补 `thePlayer` 空检查 |

### 已核验、确认无问题

- `StrafeEvent.getFriction()` 在构造时传入的正是 `EntityLivingBase.getAIMoveSpeed()`（`landMovementFactor`），FastAccel 的稳态速度公式与原版 `move_flying` 严格等价。
- `KnockbackDisplaceSlinky` 的"命中后 9 tick 内不再位移"阈值与 Slinky 源 `ticks_since_reset < 9` 一致。
- `BridgeAssistSlinky` 的推力公式（`strafe*cos - forward*sin` / `forward*cos + strafe*sin`）与原版 `moveFlying` 字节码逐项一致；`isAirBlock` 对未加载区块返回 air，不会误判。
- `WatchdogVelocity` / `VulcanVelocity` 的 motion 写入与后续 `setCancelled` 顺序未改变，仅执行线程改到主线程，语义等价。
- `ItemUseFixSlinky` 与 `isUsingItem` 的交互符合原版：使用物品时 `sendClickBlockToController` 直接跳过挖掘（不 reset），正是"边挖边吃"所需。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898（无新增），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常 |
| 安装包 | `AxtroxxClient-B9.2.jar`，md5 `58ed42cb77eb38195a177bee702335ba` 与 build jar 一致，jar 内 `VERSION=B9.2`，旧 B9.1 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 延迟衰减的修正**未实机验证**：需进服设置 reduce_delay>0 并观察击退是否平滑衰减、不再出现回弹。
- 其余结论来自字节码静态比对，实机行为仍以进服验收为准。

## B9.1 — 新模块按键语义与静态面复查

换审计角度：按键注入语义、每 tick 分配、静态集合增长、值序列化、基类 NPE。

### 修复项（1 处真 bug）

| 模块 | 问题 | 修复 |
|---|---|---|
| `AutoBlockSlinky` | 格挡期间**每 tick** 执行 `useKey.pressTime++`。原版每帧的 `KeyBinding.isPressed()` 会把 `pressTime` 递减并触发一次右键，所以持续递增等于每 tick 点一次右键——服务端会看到高频"使用/松手"，与"按一次后持续格挡"的预期相反 | 删除持续期间的 `pressTime++`；持续使用靠 `setKeyBindState(true)` 维持 `isKeyDown`，仅在开始格挡那一刻保留一次点击 |

### 已核验、确认无问题

- `BridgeAssistSlinky` / `NoUseDelaySlinky`：tick 内只设置键状态，不递增 `pressTime`，不存在每 tick 误点击。
- `OreESP.orePositions`、`Debugger.calls` 等静态集合：均有 `clear()` 路径，非无界泄漏。
- 新模块的 `NumberValue` 范围/步长全部可达，无未使用参数。
- `ModeValue` 序列化按名称、大小写不敏感，配置读写正常。
- 新增 8 个模块全部 `extends Module`（非 `Mode`），不存在 `getParent()` NPE。
- 模块禁用时监听器随 `superDisable()` 从总线注销，`WorldChangeEvent` 复位不会与 `onDisable` 冲突。
- `FastAccelSlinky` 的 `topSpeed` 即使因 StrafeEvent 被取消而残留，下一 tick 的 `onStrafe` 开头即重置为 NaN，不会误用旧值。
- `MainThreadUtil` 的 `addScheduledTask` 任务在下一帧开头按序执行，同 tick 多包顺序安全。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898（无新增），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常 |
| 安装包 | `AxtroxxClient-B9.1.jar`，md5 `6b4e39bbb7b21a16f2f31efeefdcb7db` 与 build jar 一致，jar 内 `VERSION=B9.1`，旧 B9.0 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- AutoBlock 的按键语义修正**未实机验证**：需持剑实战确认"按住持续格挡、到时长松开、不出现每 tick 抖动"。
- 其余模块本轮只做静态核验，实机行为仍以实机验收为准。

## B9.0 — 跨线程写收口 + 新模块世界切换复位

B8.9 留下的 3 个跨线程写入点全部处理，并补齐 B8.7/B8.8 新模块在切服/换世界时的状态复位。

### 跨线程写（3 处收口，累计 14 处）

| 模块 | 修复 |
|---|---|
| `WatchdogVelocity` | S12 主分支的 motionY 写入、以及改包分支的 motionX/Z 缩放，均转主线程；其余写入（PreMotion/PreUpdate/PostStrafe/Jump）本就在主线程，不动 |
| `VulcanVelocity` | S12 主分支的 motionY 写入转主线程 |
| `Watchdog1171FullBlockPhase` | `readyToTeleport` 与 `setPosition` 合并进同一主线程任务原子执行，避免同 tick 的 onMove / onBlockAABB 读到"已就绪但位置未生效"的中间态 |

收口后静态扫描：收包监听器内未包裹的裸写 `thePlayer.motion*/setPosition/setVelocity` = **0**。

### 世界切换复位（3 个新模块）

| 模块 | 复位内容 |
|---|---|
| `AutoBlockSlinky` | 归还右键、清空 lag 缓冲包、重置 blocking/冷却/fake 动画 |
| `KnockbackDisplaceSlinky` | 放弃未完成位移、清空目标与旋转状态，防止旧 yaw 带进新世界 |
| `BridgeAssistSlinky` | 归还可能仍按着的潜行键 |

（`WorldChangeEvent` 由 OptiFine 渲染侧 `RenderGlobal` 等在主线程发出，复位中改按键状态安全。）

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898（无新增），0 重复注册 |
| 跨线程扫描 | 收包裸写 = 0（此前 15 → 3 → 0） |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常 |
| 安装包 | `AxtroxxClient-B9.0.jar`，md5 `bab400cac5623ea750bcdbe89379ee6d` 与 build jar 一致，jar 内 `VERSION=B9.0`，旧 B8.9 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致（B8.9→B9.0 按规则进位大版本） |

### 风险

- 收口后收包到状态写入多了 0~1 tick 的排队，Velocity / Flight / LongJump / Phase 的**实际手感未实机验证**。
- `Watchdog1171FullBlockPhase` 把整段接管放进主线程任务后，若同一 tick 有多个 S08，会排队执行；未实机验证是否仍满足该反作弊的瞬移时序。

## B8.9 — 收包监听器跨线程写修复

`javap` 确认：`PacketReceiveEvent` 在 Netty 线程派发——原版 `checkThreadAndEnqueue` 要到
`handleXxx` 里才切到主线程，而自定义事件在 `channelRead0` 里先于它触发。因此所有在收包
监听器里直接写 `thePlayer.motionX / setPosition / setVelocity` 的模块，都存在与主线程物理
步进的竞态，表现为被击退后位移偶发被"吃掉"或抖动。

### 新增工具

- `util/MainThreadUtil.run(Runnable)`：已在主线程则直接执行，否则 `addScheduledTask`。
  注：本轮误覆盖了原有 `util/ThreadUtil`（`k(long)` 睡眠），已按原参考源 `Rise-6.9.5-main`
  逐字恢复，`Pathfinder` 的调用未受影响。

### 修复项（10 处）

| 模块 | 修复 |
|---|---|
| `VelocitySlinky` | jump/hit 模式先取消包，写 motion 转主线程 |
| `MatrixVelocity` | S12 的 motionY 写入转主线程 |
| `StandardVelocity` | 纯纵向模式（d0==0）的 motionY 写入转主线程 |
| `UniversocraftVelocity` | S12/S27 的 motionY 写入转主线程 |
| `WatchdogDamageBoostFlyDisablerVelocity` | 取消包后 motionY 写入转主线程 |
| `Grim2Velocity` | Fake S08 的 setPosition + motion 归零转主线程 |
| `GrimTestVelocity` | "Grim Full" 的 setPosition + setVelocity 转主线程 |
| `MatrixFlight` | S08 接管（setPosition + jump + 回包）整体转主线程 |
| `Matrix2LongJump` | S08 接管整体转主线程 |
| `Watchdog2Flight` | S12 的 motionY 写入转主线程 |
| `WatchdogFlight` / `WatchdogLongJump` | 删除"读取 motion 再原样写回"的 no-op 跨线程写（行为等价），并清理无用字段 `savedMotionY` |

### 保留但已记录（本轮不动）

- `WatchdogVelocity`、`VulcanVelocity`：motion 写入嵌在多分支条件里，且部分是被取消包的
  重放中间态；直接包 lambda 会改变分支语义，需按状态机整体重写。
- `Watchdog1171FullBlockPhase`：`setPosition` 属于瞬移接管，改主线程会打乱 readyToTeleport
  时序，需单元测试覆盖后再改。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898（无新增），0 重复注册 |
| 跨线程扫描 | 收包监听器内未包裹的裸写从 15 个降到 3 个（上述保留项） |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常 |
| 安装包 | `AxtroxxClient-B8.9.jar`，md5 `cf804a3311ae747f69eb6126605a146b` 与 build jar 一致，jar 内 `VERSION=B8.9`，旧 B8.8 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 改到主线程后，收包与状态写入之间多了一次任务排队，理论上晚 0~1 tick 生效；对 Velocity /
  Flight / LongJump 这类瞬态逻辑**未实机验证**，需进服确认击退手感与飞行/长跳是否如期。
- 保留的 3 个模块仍有跨线程写，本轮未改，属已知问题。

## B8.8 — B8.7 八个 Slinky 模块的回归性查修

没有新增模块。对照 `javap` 反编译的原版字节码，逐条核验 B8.7 的事件挂载点与状态机，修掉 6 处会在实机里出问题的地方。

### 修复项

| 模块 | 问题 | 修复 |
|---|---|---|
| `FastAccel - Slinky` | 挂在 PreUpdate：此时 `movementInput` 尚未按本帧按键刷新（`updatePlayerMoveState()` 在 `onLivingUpdate` 里，晚于 PreUpdate），读到的永远是上一 tick 的输入；且 motion 还没叠加输入 | 改为 StrafeEvent 算稳态速度 + PostStrafeEvent 改写水平速度，与 Slinky 的 `move_flying` 钩子对齐；顺带补 `acceleration=0` / 极小速度的除零保护 |
| `BridgeAssist - Slinky` | 同样挂在 PreUpdate：这一 tick 压潜行键，`updatePlayerMoveState()` 早在 PreUpdate 之前就执行完了，改写要晚一整 tick 才生效；`moveForward` 也是上一 tick 的值 | 改挂 PostStrafeEvent（按键已刷新、motion 已结算）；方向输入与“前进中”判断改读物理按键 |
| `KnockbackDisplaceSlinky` | 回正放在 PreUpdate：原版先跑 tick 循环（发 C03）再处理鼠标点击，命中后的偏移 yaw 还没随任何 C03 发出去就被还原，等于完全无效 | 回正与补发 C02 移到 PostMotionEvent（C03 已发出），服务端处理 C02 时用的正是偏移 yaw |
| `AutoBlock - Slinky` | `fake_block_animation` 直接写 `itemInUse`：本地没按右键，原版每帧 `onStoppedUsingItem` 会发 C07 松手包并清状态，动画闪断、服务端收到一堆使用/松手；`lag` 只设了计数，没有任何实际扣包 | 假动画改走 RenderItemEvent（`setEnumAction(BLOCK)`，与 KillAura 同法）；lag 期间真正扣住本地产生的 C07 RELEASE_USE_ITEM，结束后按序放行；攻击拦截收窄到“本模块确实接管了使用键”那一 tick |
| `NoUseDelay - Slinky` | 用物理鼠标状态判断按键：本模块自己 `setKeyBindState(false)` 后读不到，松手那一 tick 被跳过；使用被打断（换手/受击）后没有复位 | 改读 `KeyBinding.isKeyDown()`；`itemInUseCount<=0` 视为已打断并清倒计时 |
| `ItemUseFix - Slinky` | 还原时只判断左键是否按住，与“还原为清除前的状态”语义不符 | 记录清除前的值，处理完直接还原该值 |

### 未改动但已核验

- `PingFix - Slinky`：`server.a`（S00）经 `javap` 确认 `processPacket → handleKeepAlive`；收包侧 `NetworkManager` 确实在 `isCancelled` 后跳过 `processPacket`，双向丢包链路成立。
- `NoItemRelease - Slinky`：`C08.getStack()` 与 `C07.RELEASE_USE_ITEM` 的状态机与源一致。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898（本轮无新增），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常 |
| 安装包 | `AxtroxxClient-B8.8.jar`，md5 `3c646928e8ebdeeb3cd53d1d81e7b081` 与 build jar 一致，jar 内 `VERSION=B8.8`，旧 B8.7 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 以上 6 处修复**仍未实机验证**（当前只有主菜单可测）：需进服分别验收地面起步速度、搭桥贴边、手动对刀侧面击退、格挡假动画与松手卡包、边挖边吃、松手后服务端状态。
- KnockbackDisplace 依赖“C02 在回正后的同一 tick 内被服务端处理”这一时序，若服务器合并包或反作弊强校验朝向，仍可能不生效。
- FastAccel 的稳态速度按 20 tick 收敛估算，与原版精确值的偏差随药水/附魔速度放大，属预期近似。

## B8.7 — Slinky 模块移植（8 个）

Slinky 是 C++ 注入引擎（OpenSlinky），66 个模块中大部分与 Axtroxx 现有功能重复，或依赖其
nanovg 网格 / 引擎插槽。本轮只挑「Axtroxx 确实没有、且能在 Forge 事件模型下 1:1 还原」的项独立重写。

### 新模块（8 个）

| 模块 | 分类 | Slinky 源 | 说明 |
|---|---|---|---|
| `FastAccel - Slinky` | Movement | move/fast_accel.cpp | 地面按移动键时按 20 tick 后的稳态速度插值，参数 Acceleration / Require Weapon / Require Not Damaged |
| `BridgeAssist - Slinky` | Movement | block/bridge_assist.cpp | 预测下一 tick 落点，按 edge_margin 收缩后脚下有空就压住潜行，release_delay 后松开；可限制只在本来潜行/俯视/持方块时生效 |
| `KnockbackDisplaceSlinky` | Combat | combat/knockback_displace.cpp | 命中当 tick 取消原攻击、只把发包 yaw 静默侧转 angle 度；下一 tick 先补发 C02 再回正，让服务端仍按偏移 yaw 结算击退 |
| `AutoBlock - Slinky` | Combat | combat/auto_block.cpp | 持剑且目标在范围内按住右键，max_hold_time 后松开；松手按 lag_chance 卡包，fake_block_animation 只改本地 itemInUse 显示举剑 |
| `NoItemRelease - Slinky` | Player | utility/no_item_release.cpp | 记下使用物品是否需扣住松手，下一次 C07 RELEASE_USE_ITEM 直接取消；弓/鱼竿放行，三档 mode |
| `NoUseDelay - Slinky` | Player | utility/no_use_delay.cpp | 记录本次使用的总 tick 数，倒计时归零时松开使用键；Allow Desync 时客户端显示用完即松 |
| `ItemUseFix - Slinky` | Player | utility/item_use_fix.cpp | 右键被处理前清掉 isHittingBlock，下一 tick 且左键仍在按住时还原，实现边挖边吃/格挡 |
| `PingFix - Slinky` | Exploit | utility/ping_fix.cpp | 双向/单向丢弃 keep-alive（S00 收 / C00 发），服务端测不到 ping 与其它模块的额外延迟 |

### 主动排除（本轮评估）

- **TimerRange / Weapons / Piercing(实体版)**：与现有 TickBase / AutoWeapon / Piercing 重叠；实体穿透需改准星选择逻辑，与 KillAura 冲突面大，留专轮。
- **BlockESP / PlayerESP / Pointers / ModOverlay / Notifications**：依赖 Slinky 的 chunk 网格与 nanovg 覆盖层，Axtroxx 已有等价 ESP/水印/通知。
- **FastMine / FastPlace / GhostHand / Clutch**：与现有 FastBreak / FastPlace* / GhostHand* / Clutch 重复，仅参数命名差异。
- **Teams / Friends**：Axtroxx 的 TeamsExhibition / FriendManager 已覆盖，且 Slinky 版依赖其实体 flag 位。

### 实现要点

- **按键注入**：`KeyBinding.setPressed` 只改 pressed 标记，原版右键/潜行读取的是物理状态，故统一改用 `KeyBinding.setKeyBindState(keyCode, down)`；归还时用能处理负数键码（鼠标键）的 `Mouse.isButtonDown(code + 100)`。
- **静默旋转**：KnockbackDisplace 用 `RotationComponent.a(…, MovementFix.OFF, null, true, false)`——只改发包 yaw、不改本地视角、不重定向移动；并用自有 tick 计数把回正推迟到下一 tick，因为 AttackEvent 早于同 tick 的 PreUpdate。
- **假动画**：AutoBlock 的 fake 阶段吞掉本地产生的 C07 RELEASE_USE_ITEM，避免服务端反复看到「使用—松手」，本地只写 `itemInUseCount`。
- **PingFix 类名映射**：本工程反混淆后 S00=`network.play.server.a`、C00=`network.play.client.a`，已按 `javap` 实测确认。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 898 / 898（+8），0 重复注册、0 重复 import |
| 别名冲突扫描 | 新增 8 个别名均唯一；既有 9 处冲突来自 OldWTap/WTap、LegacyManager/Manager 等旧模块，未新增 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 `com.alan.clients` 异常（日志里的 OptiFine 缺纹理与 shader 编译提示为环境原有，非本轮引入） |
| 安装包 | `AxtroxxClient-B8.7.jar`，md5 `a6139f118e4be1983ff4f74efdd94df5` 与 build jar 一致，jar 内 `VERSION=B8.7`，旧 B8.6 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 8 个模块**游戏内行为均未验证**（只有主菜单可测）：FastAccel/BridgeAssist 需实走观察；KnockbackDisplace 需对玩家手动对刀看侧面击退；AutoBlock 需持剑实战看格挡/假动画；NoItemRelease/NoUseDelay/ItemUseFix 需吃东西/举盾验证；PingFix 需服务器面板看 ping。
- KnockbackDisplace 依赖「C02 早于本 tick C03」的发包顺序，若服务器合并包或反作弊比对朝向，可能不生效或被标记。
- AutoBlock 直接改本地 `itemInUse`，可能与 KillAura 的自动格挡分支争用右键状态；二者同时开启时建议只留一个。
- PingFix 丢弃服务端 keep-alive 若久未响应，部分服务器会主动踢人；建议仅在需要时短开。

## B8.6 — VehicleControl + Extinguish

继续从 FDPClient 挑零 Mixin、Axtroxx 确无的实用项。

### 新模块（2 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `VehicleControl - FDPClient` | FDPClient | 骑乘任意实体（船/矿车/动物）时用移动键自由驾驶：按视角方向平移，空格上升、潜行下降、无输入按 Glide 漂移；直接改骑乘实体 motion |
| `Extinguish - FDPClient` | FDPClient | 自动破坏周围火焰方块（发 C07 START+STOP 秒破），可隔墙、范围/延迟可调、可选 ESP 与挥手 |

### 主动排除（本轮评估）

- **NoSlowBreak**：FDP 里是空壳（只有 `handleEvents()` + 开关字段，真实逻辑在其 Mixin），不可移植。
- **BlockWalk / WaterSpeed**：与已有 Jesus / Dolphin 功能重复。
- **SmartEat**：逻辑完整但较重（饥饿/血量阈值选最优食物 + 静默进食 + 暂停战斗 + 金苹果偏好），属专轮级。
- **AutoFarm / AutoBuild / HoleFiller / Surround**：高复杂度放置/寻路/交互，反作弊敏感，留专轮。

### 实现说明

- VehicleControl：`ridingEntity` 字段 + `movementInput` 直接写 `motionX/Y/Z`；yaw = `pl + atan2(-strafe, forward)`，`motionX=-sin*r, motionZ=cos*r`；不触碰玩家自身移动。
- Extinguish：立方扫描 `Blocks.fire`（距离过滤 + `isBlockLoaded`），排序取最近；非隔墙时用 `rayTraceBlocks` 校验视线；`RotationComponent.setRotations` 转向后发 C07 START/STOP + `swingItem`；挥手包 C0A 被裁，Swing 仅保留 Normal/None。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 890 / 890（+2），0 重复注册 |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B8.6.jar`，md5 `b15cfb8894a46e3bbeba3648b7465878` 与 build jar 一致，jar 内 `VERSION=B8.6`，旧 B8.5 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 两模块游戏内行为均**未验证**：VehicleControl 需骑乘实体观察；Extinguish 需站在火附近（自动灭火可能误烧脚边其他火焰，但本模块只破坏 fire 方块）。
- VehicleControl 直接改载具 motion，与水/岩浆/碰撞的交互取决于原版载具物理，可能被服务器判定异常移动。
- Extinguish 的 C07 秒破依赖服务器未忽略即时破坏；`RotationComponent` 静默转向，若与该服反作弊的朝向校验冲突可能被标记。

## B8.5 — NoBlockInteract + TNT 危险半径圈

重新对 FDPClient/AirClient 全模块做名称级比对（含子模式噪声后按顶层分类筛），挑出两件高确定性、零 Mixin 的实用项。

### 新模块（2 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `NoBlockInteract - FDPClient` | FDPClient | 取消对可交互方块的右键交互包（容器/门/按钮拉杆/红石/杂项分类开关），避免战斗/走位时误开箱子、误触开关；只拦 C08 方向 0..5，可选仅潜行生效。与 NoEntityInteract（实体交互）互补 |
| `TNTDangerZone - FDPClient` | FDPClient | 在每个已点燃 TNT 处画 8 格爆炸半径水平圆环（可选半透明填充），提示别站进爆炸范围；与 TNTTimer（引信计时框）互补 |

### 实现说明

- NoBlockInteract：`C08PacketPlayerBlockPlacement.getPlacedBlockDirection()` 0..5 表示对方块面交互（255=对空气用物），按方块类别（Chest/EnderChest/Furnace/Door/FenceGate/TrapDoor/Button/Lever/RedstoneDiode/Note/Cake/Cauldron/FlowerPot/Sign/CommandBlock 等）分发开关；`getPosition()` 先 `isBlockLoaded` 守卫。
- TNTDangerZone：`world.getEntities(EntityTNTPrimed.class, predicate)` 取范围内 TNT，用 GL_LINE_LOOP（+可选 TRIANGLE_FAN）按相机偏移画水平圈；整套 GL 变换/状态用 `glPushAttrib + pushMatrix + try/finally` 成对恢复。
- 两者均不新增发包路径（NoBlockInteract 只取消、TNTDangerZone 纯渲染）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 888 / 888（+2），0 重复注册 |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B8.5.jar`，md5 `4bc6d75e0571093c1fd8026bfc56b102` 与 build jar 一致，jar 内 `VERSION=B8.5`，旧 B8.4 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 两模块游戏内行为均**未验证**：NoBlockInteract 需对着各类方块右键实测（注意它会阻止你正常开箱子/按按钮，按需开分类开关）；TNTDangerZone 需点燃 TNT 观察圈。
- NoBlockInteract 取消的是发包，客户端本地仍可能有右键动画；只拦方块面交互，不影响对空气使用物品（吃/拉弓/放方块）。
- TNTDangerZone 的 8 格是 1.8 爆炸力 4 的近似波及半径，非精确伤害边界。

## B8.4 — 低危项收尾（GL 状态 / 每帧分配 / 布局）

延续 B8.3，把三路深审中剩余的低危项修完。

### 修正

- **RenderUtil 贴图/阴影绘制 GL 状态泄漏**：`image()`、`a(int,…)`、`dropShadow()`、`drawLine()`
  开启 blend/alpha/test/lineWidth/变换后未还原，污染同帧后续渲染 → 统一用
  `glPushAttrib(GL_ENABLE_BIT|CURRENT_BIT|LINE_BIT)` + try/finally `glPopAttrib()` 成对恢复；
  同时去掉手动 `glTexParameteri` 强制 NEAREST 造成的纹理滤镜残留（改由调用方绑定纹理决定）。
- **ModernTargetInfo 头像 alphaFunc 残留**：`alphaFunc(516, 0.0)` 未还原 → 绘制后复位 0.1。
- **ModernInterface 药水列表 O(n²)**：每行用 stream 反查 PotionEffect（两次 I18n.format + 逐行查找）→
  构建时用 `Map<名称, PotionEffect>` 一次映射，渲染时 O(1) 取值。
- **CreidaInterface**：`drawEntry` 外层 enable/disableBlend 会关掉调用方开启的 blend → 删除（字体自管理）；
  行高改为按 24pt 字体高度计算（原来 24pt 字比行距高导致相邻条目重叠）；6 处恒定 `new Color` → static final。
- **ScoreBoard 宽度**：`maxWidth` 用未过滤的原始集合（含 "#" 隐藏行）计算 → 改用实际渲染的 `this.collection`。
- **ClassicInterface**：每帧 `new SimpleDateFormat` → static 缓存，且仅 showTime 开启时才格式化；
  自定义名清空后 `return null` 致水印消失一帧 → 重置默认名后递归返回，不再返回 null。
- **RueSessionStats**：每帧 `new Vector2d` 覆盖拖拽尺寸 → 仅尺寸不符时重建；`onServerJoin` 未重置 `time`
  致旧时长残留 → 加入重置。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 886 / 886（无增删），0 重复注册 |
| 别名冲突 / 数值越界 / 模式默认值 | 0 / 0 / 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B8.4.jar`，md5 `a7383e1537f4d08aac5e9a95c66a022a` 与 build jar 一致，jar 内 `VERSION=B8.4`，旧 B8.3 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险 / 保留项

- 全部为渲染状态/分配/布局修复，**未实机验证外观**：GL 状态恢复是标准 push/pop，风险低；但 Creida 行高与
  ModernInterface 药水顺序的变化需进游戏看一眼是否观感正常。
- **MoveUtil strafe 的 70F 未改**：与 direction()/fixMovement 的 90F 不一致，但疑为特定 bypass 的调参，
  无实测依据不敢统一，保持原状并在此记录。
- `glPushAttrib/popAttrib` 是状态栈操作，个别驱动对深层栈有限制，本次每方法只压一层，风险可忽略。

## B8.3 — 深度查修（三路深审确认项修复）

三路并行深审（新模块 / 共享工具 / 渲染 HUD）产出约 30 条线索，本轮修复其中已复核确认的高/中危项（共享工具影响面最广，优先）。

### 共享工具（高杠杆）

- **MoveUtil.getLastVelocityDelta**：`hypot(crI, crI)` 复制粘贴错误（crI=velX、crK=velZ，已用字节码核实），
  忽略 Z 轴且 X 放大约 √2 倍 → 改为 `hypot(crI, crK)`。
- **ColorUtil.a(混色)**：`new Color(i,j,k)` 丢失 alpha（恒 255），取色器透明渐变失效 → 改为 alpha 也参与插值的 4 参构造。
- **ColorUtil.brighter**：只有下限无上限，factor>1 且分量>127 时 new Color 抛 IllegalArgumentException → 加 `Math.min(255,…)`。
- **RenderUtil.isInViewFrustrum**：静态 `Frustum` 只在类加载时 init 一次裁剪平面，`setPosition` 不刷新矩阵 →
  改为每次 `new Frustum()`（构造时 `ClippingHelperImpl.getInstance()` 会按当前 GL 矩阵重新 init），修复视锥剔除 stale。
- **RenderUtil.f()**：裸 `GL11.glColor4d` 不更新 GlStateManager 颜色缓存，导致后续同值 `GlStateManager.color` 被跳过、颜色错乱 →
  改走 `GlStateManager.color(...)`。
- **MoveUtil.ve()**：假玩家 `addEntityToWorld(-99999)→onUpdate→removeEntityFromWorld` 无 try/finally，
  onUpdate 抛异常会永久滞留世界 → 包 try/finally 确保移除。

### 渲染 HUD

- **ModernTargetInfo**：`d4 / getMaxHealth()` 未防 0（服务端置 0 会 NaN 毁血条）→ 分母 `Math.max(0.1F,…)`；
  并在 onRender2D 入口补 thePlayer/theWorld 判空（getAdvantage 会解引用）。
- **PotionHUDBase**：`potion.getName()` 直接显示翻译键（如 `potion.moveSpeed`）→ 改 `I18n.format`。
- **CoordsWizClient**：坐标用 `(int)` 截断，负坐标偏移一格 → 改 `MathHelper.floor_double`。
- **CreidaInterface / WatermarkBase**：补 theWorld/thePlayer/hideGUI 守卫（原来主菜单/F1 仍绘制）。

### 新增模块

- **AntiObbyTrap**：raytrace 用实体选取半径（3.0）而非方块 reach → 改用 `playerController.getBlockReachDistance()`。
- **AutoBlockIn**：① 材质评分表用现代 snake_case，本 jar 真实注册名是 `wood/whiteStone/stainedGlass/clayHardened/...`，
  5 项永久失配 → 改真实名；② 冷却期内仍做全量 findPlaceData+raytrace → 先廉价统计进度、冷却直接 return；
  ③ fallback 未排除树苗/花 → 过滤 `BlockBush`；④ 进度 HUD 每帧 String.format+new Color → 按 progress 变化缓存。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 886 / 886（无增删），0 重复注册 |
| 别名冲突 / 数值越界 / 模式默认值 | 0 / 0 / 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B8.3.jar`，md5 `024126b58b301bff48fafb1cbc72dabe` 与 build jar 一致，jar 内 `VERSION=B8.3`，旧 B8.2 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 未做（低危、按需再处理）

- RenderUtil 贴图绘制/dropShadow 的 blend/纹理参数还原、ModernInterface 药水列表每帧 O(n²)、
  ScoreBoard 宽度用错集合、ClassicInterface 每帧 SimpleDateFormat、Creida 常量色与行距 —— 均为渲染细节，
  风险与收益需实机观察后再定，避免无测试情况下改 GL 状态引入回归。
- MoveUtil strafe 用 70F 与 direction() 90F 不一致：可能是特定 bypass 的调参，未擅自统一。

## B8.2 — AntiObbyTrap（剩余候选评估后的唯一可移植项）

评估 LeaderClient 剩余候选：AutoLava 与 Ignite 高度重复（跳过）；MotionBlur 需帧缓冲钩子
（Render2D 挂不住真正的运动模糊）；BorderlessWindowed 有 macOS Display 补丁兼容风险。
唯一独特且可移植的是 AntiObbyTrap。

### 新模块（1 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `AntiObbyTrap - LeaderClient` | LeaderClient | 头卡进实心整块（黑曜石陷阱）时，跳过陷阱块重新 raytrace，把准星命中覆盖为外部方块（或 MISS），让玩家能选中/挖掘外部方块自救 |

### 实现说明

- 原版逻辑在 MixinWorld 的 rayTraceBlocks redirect；本项目无 Mixin，改用 `MouseOverEvent.a(hit)` 覆盖。
  **已反编译 EntityRenderer.getMouseOver 核实钩子语义**：事件先于 raytrace 派发，`dC()` 非 null 时
  直接 `mc.objectMouseOver = dC()` 并 return，跳过常规 raytrace——覆盖路径成立。
- 判定「头在块内」：眼睛所在格为实心整块且碰撞箱包含眼睛点（与原版 isInsideBlock 一致）。
- 跳过逻辑：从眼睛沿视线 raytrace，命中陷阱块则越过命中点继续，最多 8 段，命中外部块或到达末端 MISS。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 886 / 886（+1），0 重复注册 |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B8.2.jar`，md5 `6cb33512914e4ee91db1e2af98d76e03` 与 build jar 一致，jar 内 `VERSION=B8.2`，旧 B8.1 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 游戏内行为**未验证**：需真实黑曜石陷阱卡头场景。
- 覆盖准星命中会影响所有依赖 objectMouseOver 的模块（挖掘/放置/攻击选中），仅在「头在实心块内」时触发，正常情况不介入。
- 跳过 raytrace 最多 8 段，极端厚墙可能仍选不到外部块（与原版限制类似）。

## B8.1 — 重筛参考源 + 三 HUD + 简化 AutoBlockIn

重新定向筛选 LeaderClient/Spicy/WizClient/Evergreen/Hydrogen（LeaderClient 此前挖得最浅）。
结论：Spicy 已无可移植项（模块体全是空壳，逻辑在改过的渲染源码里）；其余源剩少量实用项。

### 新模块（4 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `Coords - WizClient` | WizClient | 可拖动 HUD 显示 X/Y/Z + 生物群系；群系每秒缓存避免每帧查 chunk |
| `Memory - WizClient` | WizClient | 内存占用百分比 + 已用/最大 MB HUD，500ms 刷新 |
| `Clock - WizClient` | WizClient | 现实时间 HH:mm HUD，分钟补零（原版不补），每秒缓存 |
| `AutoBlockIn - LeaderClient` | LeaderClient | 自动方块封身（脚部四周 + 头部四周 + 头顶 9 格），按材质评分优先黑曜石；复用 BlockPlaceUtil；进度 HUD。**简化版**：直接对空气格找邻居放置，不做原版 BFS 空中寻路 |

### 主动取舍（未做项及原因）

- **AntiBlind（Hydrogen）**：与已有 AntiDebuff（移除失明/反胃）功能重复，跳过。
- **BorderlessWindowed（Evergreen）**：与本机 macOS Display 补丁（DisplayPatcher，防 AppKit 崩溃）有兼容风险，
  且无法无人值守实测窗口模式切换，暂缓以免在用户机器上引入崩溃。
- **AutoBlockIn 完整 BFS 版**：原版含空中节点 BFS 寻路 + 逐支撑块 raytrace + 渐进转头，复杂度高、反作弊敏感，
  本轮先落地稳妥的简化 surround 版，完整版留专轮。
- **MotionBlur / AutoLava / AntiObbyTrap（LeaderClient）**：分别需 shader accessor / 右键反射 / rayTrace redirect，
  适配量大，留待后续。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 885 / 885（+4），0 重复注册、0 重复 import |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B8.1.jar`，md5 `bef64004efd1eb4cf96866d1f86f91f0` 与 build jar 一致，jar 内 `VERSION=B8.1`，旧 B8.0 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 四模块游戏内行为均**未验证**：三 HUD 进游戏即可见；AutoBlockIn 需快捷栏有方块且站定。
- AutoBlockIn 简化版不做 BFS，遇到悬空/无支撑地形可能封不严（原版 BFS 正是为此）；会真实改变地形把自己封住，注意别困死自己。
- AutoBlockIn 放置同样走 BlockPlaceUtil 的强制潜行包逻辑，短暂改服务端潜行态（finally 还原）。

## B8.0 — 大版本质量门（全量审计 + 延长回归）

大版本进位。本轮不做新功能，对 B5.5 以来累计 +29 个模块做一次全量质量收口。

### 全量审计结果

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 881 / 881，0 重复注册、0 重复 import |
| 别名冲突（全量解析 aliases） | 0 |
| NumberValue 默认值越界 | 0 |
| ModeValue 默认值不存在 | 0 |
| 包监听器判空（精确复核） | 修复 1 处真实漏网，其余为构造器赋值已判空的误报 |

### 修正（3 处）

- **WatchdogWater118LongJump**：PacketReceive 体只判 `replaying` 未判 thePlayer，S12 分支直接
  `thePlayer.getEntityId()` 在切服瞬间会 NPE（事件总线吞掉但违反红线）。补 `thePlayer == null` 早退。
- **HackerDetector / ItemAlerts**：原来靠周期 `removeIf` 清理跨世界实体（最长 5/10 tick 延迟），
  补 `WorldChangeEvent` 即时清空 dataMap / heldAlerts / armorAlerts / invisibleAlerts，换服更干净。

### 回归

- 编译通过（reservedNames / staleLiterals / mixedBoxMerge 全过）。
- **60 秒延长启动回归**（高于常规 35 秒）：0 SIGILL、0 Java 异常、0 [Event] 报错，正常到主菜单并 Stopping server。
- 安装包 `AxtroxxClient-B8.0.jar`，md5 `dd46748e66a34857f12ae1d6370fed34` 与 build 一致，jar 内 `VERSION=B8.0`，旧 B7.9 jar 已删除，六处版本同步。

### B5.5 → B8.0 累计成果（接手以来）

- **模块 852 → 881（+29）**：MoonLight/WizClient/Evergreen/Spicy/FDPClient/AirClient 六源移植，
  含 AutoWeapon/AutoRod/ReachDisplay/ContainerWalk/AntiHunger/ExtraControls/LowHpTint/ItemCounter/
  HoleESP/GUICloser/NoEntityInteract/LogoffSpot/ComboCounter/StrongholdFinder/NoBooks/InventoryTracker/
  NewChunks/AvoidHazards/ItemScroller/AutoDisable/IceSpeed/FastStairs/PotionSaver/PointerESP/Ignite/
  AutoTrap/BedDefender/PerfectHorseJump 等。
- **参考源 6 → 8**：新增 FDPClient、AirClient（均 GPL-3.0，独立重写，未用任何破解/盗版源码）。
- **共享基建**：BlockPlaceUtil（放置）、ProjectionComponent.point（坐标投影）、TargetComponent.renderCached（渲染缓存）。
- **稳定性**：73 处包监听判空、3 个架构级崩溃/泄漏源收口（AutoStuck 同步化、BedPlates 主线程分片、
  ChatImageManager LRU）、配置原子写 + 异常兜底、ClickGUI 关闭/输入一致性、数十处状态泄漏与每帧分配整治。

### 风险

- 全部新增模块的游戏内行为**仍未实机验证**（无人值守只能到主菜单）；放置/攻击类模块建议进服小范围试用。
- 大版本未做 Forge 链实机验证（本机无 Forge 1.8.9），OptiFine/独立启动链已验证。

## B7.9 — 放置三件套深审修复 + PerfectHorseJump

本轮深审 B7.8 新增的放置代码（AutoTrap/BedDefender/BlockPlaceUtil，此前未审计），
修复 10 处缺陷，并补 1 个实用小模块。

### 新模块（1 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `PerfectHorseJump - AirClient` | AirClient | 每 tick 马跳蓄力计数置 9、蓄力置满，骑马永远满跳。本 jar 字段为 private，用一次性反射写入 |

### 放置代码修正（10 处）

| 位置 | 缺陷 | 修复 |
|---|---|---|
| AutoTrap | **Top 模式完全无效**：头顶用 up(1) 是目标身体格，被实体遮挡判定恒拒，Full 退化为 Feet | 头顶格改 up(2) |
| BlockPlaceUtil | 邻居未排除可交互方块，右键箱子/工作台/床会先触发激活而非放置 | place() 放置期间发 START_SNEAKING/STOP_SNEAKING 包（原本不潜行时），服务端走放置分支 |
| BedDefender | 只试最近一格，被遮挡/不可见即整体停摆 | 按距离逐格尝试直到成功 |
| BlockPlaceUtil | 实体遮挡判定过宽，掉落物/经验球/箭也阻断放置 | 仅对 EntityLivingBase 判遮挡 |
| AutoTrap | 每候选格重复调用 findPlaceData（两次 O(实体表)） | 过滤阶段缓存 PlaceData 到 Map |
| BedDefender | 排序后又手动找最近，冗余 | 删手动扫描，直接按 rebuild 排序顺序遍历 |
| AutoTrap/BedDefender | raytrace 只核对命中块不核对命中面，rotation 瞄块中心而非提交面 | rotationTo 改用 faceCenter，追加 raytrace.sideHit==data.side 校验 |
| BedDefender | 缺 currentScreen 守卫，开背包仍切槽放置 | 补 currentScreen!=null 提前返回 |
| BlockPlaceUtil | setSlot 在 try 外，切槽抛异常则 finally 不执行 | setSlot 移入 try 首行 |
| AutoTrap/BedDefender | 无方块/路径失败早退不清标记，Mark 渲染上一格 | 早退分支统一置 null |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 881 / 881（+1），0 重复注册、0 重复 import |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.9.jar`，md5 `9bf6fcfaae354f9c55f7b52ecdbfa977` 与 build jar 一致，jar 内 `VERSION=B7.9`，旧 B7.8 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 放置修复与马跳均**未实机验证**：AutoTrap/BedDefender 需真实地形 + 方块；PerfectHorseJump 需骑马。
- place() 强制潜行包会短暂改变服务端潜行状态（finally 立即还原）；若玩家本就潜行则不发，避免干扰。
- PerfectHorseJump 反射依赖 horseJumpPowerCounter/horseJumpPower 字段名，上游换 jar 需重核（失败静默不生效）。
- raytrace 追加面校验后，从背面命中邻居的情况会被跳过（更严格、更符合服务端校验）。

## B7.8 — AutoTrap / BedDefender 专轮（放置基建）

本轮 2 个高价值 PvP/BedWars 模块 + 一套共享放置基建。此前因 raytrace/放置复杂度暂缓，本轮落地。

### 新模块（2 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `AutoTrap - AirClient` | AirClient | 自动在目标四周/头顶放方块困人（Full/Top/Feet）；计算朝向 raytrace 校验 + 静默切槽放置 + C05 视角包；排除好友/同队/机器人；Mark 画目标框 |
| `BedDefender - AirClient` | AirClient | 扫描附近床（半径 4，每 5 tick），自动在其五面空气格放方块护床；默认仅潜行生效；找实心邻居点击 + raytrace 校验 |

### 配套：共享放置基建 `util/player/BlockPlaceUtil`

- `findBlockSlot`（快捷栏可用方块，排除花/树苗）、`rotationTo`/`raytrace`（用计算朝向，不污染客户端视角）、
  `findPlaceData`（目标格整块 AABB 判实体遮挡 + 找最近实心邻居与点击面）、`faceCenter`（绝对面中心 hitVec）、
  `place`（静默切槽 + onPlayerRightClick + swing + finally 还原槽位）。

### 修正原版 LB 的两处不可靠写法

- AutoTrap 原版对**空气目标格**取 `getCollisionBoundingBox`（恒 null）判实体遮挡，会导致永远找不到放置点；
  改为目标格整块 `AxisAlignedBB` 与实体包围盒相交判断。
- BedDefender 原版对空气格直接 `onPlayerRightClick`（点击面/坐标不匹配，服务端拒）；
  改为与 AutoTrap 一致的「找实心邻居 → raytrace 校验 → 点邻居面」正确路径。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 880 / 880（+2），0 重复注册、0 重复 import |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.8.jar`，md5 `6bc7c424b369c2c0e955f4824fc49b06` 与 build jar 一致，jar 内 `VERSION=B7.8`，旧 B7.7 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 两模块游戏内行为均**未验证**：AutoTrap 需近距离敌人 + 快捷栏有方块；BedDefender 需床地形 + 潜行。
- 均为攻击性/改变地形行为，严格反作弊可能标记快速放置/异常视角；放置延迟默认 300/500ms 可调高降低风险。
- AutoTrap 会困住目标但也可能挡自己视线/走位；BedDefender 默认 OnSneakOnly 降低误触发。
- raytrace 用 `getBlockReachDistance()`（生存约 4.5），超距邻居会被校验跳过，符合原版限制。

## B7.7 — 深度查修（新模块 9 处 + 三个架构级风险收口）

本轮不加模块。两路并行深审：一路查 B7.5/B7.6 新增 6 模块，一路深挖此前暂缓的三个架构级风险，
全部修复。代理反编译核实了 onPlayerRightClick 的 hitVec 语义、ItemBucket raytrace 读真实视角等关键事实。

### 新模块修正（9 处）

| 模块 | 缺陷 | 修复 |
|---|---|---|
| Ignite | hitVec 传方向单位向量而非绝对坐标 → C08 面内偏移非法被服务端拒 | 改为点击面中心的绝对坐标 |
| Ignite | 岩浆桶只发 C05 不改客户端视角，raytrace 仍用真实准星 → 倒错位置 | sendUseItem 前临时写入客户端 yaw/pitch，finally 还原 |
| Ignite | 无目标过滤（好友/同队/盔甲架都点） | 排除盔甲架 + FriendManager/Teams 过滤 |
| Ignite | 切槽/视角还原无异常保护 | 整段包 try/finally |
| PointerESP | 3D 路径无 glPushAttrib，硬编码还原假设先前状态；draw 异常泄漏矩阵 | 2D/3D 均 pushAttrib + try/finally pop |
| FastStairs | walkingDown 锁存态平地不解除 → 持续下砸/抑制上行 | 每 tick 按 posY<lastTickPosY 重算 |
| FastStairs | 换世界不复位状态 | 加 WorldChangeEvent 复位 |
| PotionSaver | 取消静止包不豁免 onGround 翻转/传送确认 → 服务端失同步 | 增加 packet.isOnGround()==player.onGround 条件 |
| AutoDisable | pendingReason 跨服残留 → 下个服务器开局误关 | WorldChangeEvent 先无条件清 pending |

### 架构级风险收口（3 处，此前暂缓项）

- **AutoStuck（后台线程读世界 → 崩溃源）**：删除 executor/searchFuture，`findLandingSpot` 改在主线程
  PreUpdate 同步执行（顺带消除 targetRotations 可见性竞态），每点加 `isBlockLoaded` 守卫。
  触发条件苛刻（坠虚空+有珍珠，每局≤3 次），同步化代价极小。
- **BedPlates（后台线程数千万次 getBlockState → 常态崩溃/卡顿源）**：裸 Thread 改为
  **主线程分片状态机**——PreUpdate 每 tick 按 2 万次 getBlockState 预算推进游标，列底 `isBlockLoaded`
  守卫跳过未加载区块，MutableBlockPos 复用，HashSet 去重；扫完一次性替换 bedPositions（旧结果保留到新结果就绪）。
  换世界/开关模块重置游标。渲染/entries 逻辑零改动。
- **ChatImageManager（图片缓存只增不减 + shutdown 死代码 → 显存/堆泄漏）**：images 改
  accessOrder LinkedHashMap（synchronizedMap），新增 96 张上限 LRU，**渲染线程**淘汰最久未访问且已完成/失败
  的条目并 `TextureUtil.deleteTexture`（跳过在途下载）；新增 `clearImages()` 由 Chat 的 WorldChangeEvent 调用
  （不动两个线程池，避免杀死静态解码池）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 878 / 878（无增删），0 重复注册 |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.7.jar`，md5 `f7edb53be004f490d6f3d8c37a2a429a` 与 build jar 一致，jar 内 `VERSION=B7.7`，旧 B7.6 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 全部为逻辑/线程/资源修复，**未实机验证**：Ignite 需打火石/岩浆 + 敌人；BedPlates 需床地形观察渐进扫描；
  AutoStuck 需坠虚空场景；ChatImageManager 需大量聊天图片观察显存。
- BedPlates 扫描从「瞬间」变为数秒渐进（5s 间隔 + 每 tick 预算），大半径下首帧结果可能不完整，属预期。
- ChatImageManager LRU 淘汰后再出现的 URL 会重新下载（queuedUrls 已清），行为可接受；
  下载线程仍可能向已清空的 images 回填，但 synchronizedMap 保证安全。
- Ignite 临时改客户端视角期间若被其他模块读取视角可能有一帧偏差（finally 立即还原）。

## B7.6 — AirClient 第二波（PointerESP / Ignite）

本轮 2 个模块。AutoTrap / BedDefender 因含 raytrace 校验 + 复杂旋转/放置基建，
未经实机 rushed 移植风险高，**留待专轮**先做放置基建再搬，不在本轮硬塞。

### 新模块（2 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `PointerESP - AirClient` | AirClient | 屏幕中心周围画箭头指向视野外敌人，2D 屏幕 / 3D 地面两种；Solid/Line/LoopLine 箭头样式，血量配色 + 距离透明度衰减，尺寸/角度/半径/距离可调 |
| `Ignite - AirClient` | AirClient | 自动用打火石/岩浆桶点燃附近未着火敌人；静默切槽 + 先发 C05 视角包再使用/放置，完成还原槽位与视角，500ms 节流 |

### 实现说明（适配点）

- PointerESP：实体列表复用 `TargetComponent.renderCached`（50ms 缓存，避免每帧全量扫描）；
  血量色按 health/maxHealth 从红到自定义色插值，可选含吸收量；yaw 用混淆字段 `pl`；
  2D/3D 的 GL 变换与原版一致（3D 用 0.01 缩放 + 旋转）。
- Ignite：`SilentHotbar` → `SlotComponent.setSlot/getItemStack`；`onPlayerRightClick`/`sendUseItem`
  签名已 javap 核对；C05 视角包用 `PacketUtil.sendNoEvent` 保证先于使用包到达；
  原版 `C0APacketAnimation`（被裁）→ `swingItem()`；岩浆桶走 sendUseItem，打火石走六面邻居点击。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 878 / 878（+2），0 重复注册、0 重复 import |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.6.jar`，md5 `78153d12650506764dbcf5c3af7f3395` 与 build jar 一致，jar 内 `VERSION=B7.6`，旧 B7.5 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 两模块游戏内行为均**未验证**：PointerESP 需视野外有敌人；Ignite 需打火石/岩浆桶 + 近距离敌人。
- Ignite 会真实放置方块/倒岩浆并短暂改变服务端视角，属攻击性行为，严格反作弊可能标记；
  岩浆桶可能误伤自己/地形，默认开启 Lava 需注意。
- PointerESP 复用 TargetComponent 缓存，会排除好友与同队（与原版 isSelected 略有差异）；
  3D 模式的地面箭头依赖渲染矩阵，极端视角下可能贴地不准。

## B7.5 — AirClient 第一波四模块（新参考源）

新增参考源：`ExternalSources/AirClient`（GitHub lmx0721/AirClient，GPL-3.0，LiquidBounce legacy
内核，1.8.9，Kotlin）。本轮挑 4 个零 Mixin、纯事件/公开字段、Axtroxx 确无的模块独立重写。
（探测确认 CCBlueX/LiquidBounce-Legacy 与 Wurst-Imperium/Wurst-Client 已不可公开访问。）

### 新模块（4 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `AutoDisable - AirClient` | AirClient | 被拉回(S08)/死亡/换世界时自动关闭一组高风险模块并提示；模块列表逗号分隔可配（默认 KillAura,Scaffold,Flight,Speed），Chat/Notification 两种提示 |
| `IceSpeed - AirClient` | AirClient | 改冰/浮冰 slipperiness + 冰面疾跑速率叠加；NCP/AAC/Spartan 三模式，关闭还原 0.98 |
| `FastStairs - AirClient` | AirClient | 上/下楼梯加速，Step/NCP/AAC3.1.0/3.3.6/3.3.13 五模式，AAC 系可选 LongJump |
| `PotionSaver - AirClient` | AirClient | 站定且未用物品时取消静止 C03 移动包减缓药水计时（与 PotionExtender 机制不同） |

### 实现说明（适配点）

- AutoDisable：原版硬编码模块对象 + addModule API，这里改为**按名字配置**（别名匹配 ModuleManager.getAll）；
  S08 在 Netty 线程只置 volatile pending 标记，真正关闭在主线程 PreUpdate 执行，避免跨线程触发 onDisable。
- IceSpeed：`Block.slipperiness` 为 1.8.9 公开字段，直写；`isMoving` 用 MoveUtil.isMoving()。
- FastStairs：原版 `prevChasingPosY` 用 `lastTickPosY` 等价替代；`tryJump` 用 `motionY=0.42`；
  原版「Speed 启用时让位」联动省略（本项目 Speed 为多变体，避免误判）。
- PotionSaver：C03 的 `isMoving()/isRotating()/getX/Y/Z()` 已 javap 核对；取消条件与原版一致。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 876 / 876（+4），0 重复注册、0 重复 import |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.5.jar`，md5 `ab1c823d1f379809e4b9c3fd60fad4c1` 与 build jar 一致，jar 内 `VERSION=B7.5`，旧 B7.4 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 四模块游戏内行为均**未验证**：AutoDisable 需真实拉回/死亡；IceSpeed/FastStairs 需冰面/楼梯地形；
  PotionSaver 需喝药后站定观察计时。
- IceSpeed/FastStairs 直接改全局方块摩擦/玩家 motion，与 Speed/Step/Flight 同开可能叠加异常，建议单独使用。
- PotionSaver 取消移动包属服务端状态欺骗，严格反作弊可能判定异常（与原版 LB 行为一致）。
- AutoDisable 默认列表里的 Flight/Speed 按别名匹配；若用户用的是变体（如 Speed - Zen），需把变体名加进列表。

## B7.4 — 新增模块深度自查（B5.6–B7.3 的 20 个模块）

本轮不加模块。对近期新增、尚未专门审计的 20 个模块逐个读源码 + 反编译核实线程模型，
修复 10 处真实缺陷。代理同时确认 AutoWeapon/AutoRod 等的线程模型无误（攻击包来自主线程）。

### 修正

| 模块 | 缺陷 | 修复 |
|---|---|---|
| HoleESP | `isOpenColumn` 不校验底部实心，悬空深坑/悬崖边被误标安全坑 | 追加 `pos.down(depth)` 必须实心 |
| LogoffSpot | 走出追踪距离也被判「下线」误标；spots 按名字只增、长局无界 | 只在玩家真正从世界消失才建点；加 TTL（默认 300s）+ 128 上限淘汰最旧 |
| NewChunks | chunks 表长途跑图无界增长；Smooth 每旧区块每帧 24 次 new ChunkCoordIntPair | key 改打包 long（邻近查询零分配）；每 60 帧逐出 2× 渲染距离外的区块 |
| StrongholdFinder | `resetOnWorldChange=false` 时 knownEyes 跨世界保留，实体 ID 复用致新眼被跳过；throwsList 只增 | 换世界无条件清 knownEyes；throwsList 上限 64 |
| LowHpTint | 颜色缓存只比 alpha，改 Color 设置永不生效 | 同时记录 base RGB，颜色变化即重建 |
| ComboCounter | lastTarget 强引用旧世界实体，换世界不清（钉住旧 World 无法 GC） | 加 WorldChangeEvent 清 combo/lastTarget/lastHit |
| AutoAuthenticate | `pass` 子串计数误触发（"pass verification"/"bypass"） | 改完整词边界正则计数 |
| InventoryTracker | 每 tick 对 36 槽无条件 getDisplayName + new Snapshot（无变化也全量重建） | 先比 item/meta/count，仅新增/换物品才取显示名；数量变化复用旧名 |
| GUICloser | 延迟到期后界面仍开时每 tick 重编译正则 | 按 filter 字符串缓存编译好的 Pattern |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 872 / 872（无增删），0 重复注册 |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.4.jar`，md5 `553c0a8f898235d8310d5a3c715c0de4` 与 build jar 一致，jar 内 `VERSION=B7.4`，旧 B7.3 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 修复均为逻辑/性能/状态层面，**未实机验证**；HoleESP 底部校验会让「无底深坑」不再标记（更严格、更正确）。
- LogoffSpot 的 TTL/上限是新增约束，极端情况下旧下线点会被提前淘汰（默认 5 分钟 / 128 个，可调）。
- NewChunks 远处区块逐出后，折返时该区块需重新被包标记才会再显示（与「持久化」语义略有出入，但避免无界内存）。

## B7.3 — FDPClient 第三波三模块（NewChunks / AvoidHazards / ItemScroller）

FDPClient 移植收尾轮，三个需要适配的模块全部落地。至此从 FDPClient 共移植 11 个模块。

### 新模块（3 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `NewChunks - FDPClient` | FDPClient | 用区块包区分新生成/旧加载区块（旧区块出现流动水/岩浆更新 = 新生成），地面画区块框；新绿旧红、邻近渐变、距离/Y 高度/持久化可调 |
| `AvoidHazards - FDPClient` | FDPClient | 把火/网/仙人掌/岩浆/水/雪层碰撞箱改整块、压力板改 0.25 高，避免走进去；水保留落水免摔判定 |
| `ItemScroller - FDPClient` | FDPClient | 容器内按住鼠标拖过格子逐个 shift 转移，每格一次；左/右/双键可选，光标有物品时不介入 |

### 实现说明（适配点）

- NewChunks：包事件在 Netty 线程，状态用 `ConcurrentHashMap`；S21/S26/S22/S23 的访问器已用 javap 核对
  （`getChunkX/getExtractedSize/getChangedBlocks/getBlockState` 等）。区块框用 `RenderUtil.drawBoundingBox`
  画 0.01 高的扁盒（轮廓近似 FDP 的填充面）；颜色渐变自写 lerp（本项目 ColorUtil 无插值方法）。
- AvoidHazards：复用已有 `BlockAABBEvent.setBoundingBox`，无需新 Hook；雪用 `Blocks.snow_layer`（层），
  水/岩浆含静态与流动两种；压力板单独设 0.25 高后 return。
- ItemScroller：FDP 的 `MixinGuiContainerAccessor.hoveredSlot` 不可用，改为**反射 `guiLeft/guiTop`（一次性缓存）
  + 鼠标坐标推算槽位**；quick-move 用 `playerController.windowClick(windowId, slot, 0, 1, player)`；
  光标物品用 `inventory.getItemStack()` 判断（此 jar 的 itemStack 字段走访问器）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 872 / 872（+3），0 重复注册、0 重复 import |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.3.jar`，md5 `31cb994b23456320217e292e4488d7c6` 与 build jar 一致，jar 内 `VERSION=B7.3`，旧 B7.2 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 三模块游戏内行为均**未验证**：NewChunks 需进服观察新区块；AvoidHazards 需危险地形实测碰撞；
  ItemScroller 需容器内拖拽实测。
- AvoidHazards 把水改成整块碰撞会**阻止正常入水**（默认开启 Water），游泳/落地水玩法需手动关 Water；
  这是 FDP 原版行为，但务必注意。
- ItemScroller 的槽位推算依赖 `guiLeft/guiTop` 字段名与 17px 槽位尺寸（原版标准）；反射失败时模块静默不生效。
  非标准容器 GUI（自定义槽位布局）可能推算不准。
- NewChunks 的「流动液体 = 新区块」是启发式，人工倒水/岩浆也会误标（与 FDP 一致）。

## B7.2 — FDPClient 第二波五模块（长程移植）

继续从 `ExternalSources/FDPClient`（GPL-3.0）按逻辑独立重写，本轮一次落地 5 个。

### 新模块（5 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `LogoffSpot - FDPClient` | FDPClient | 记录范围内玩家最后位置，消失后画框 + 名牌（名字/距离），重现或走近移除；可聊天播报 |
| `ComboCounter - FDPClient` | FDPClient | 连击计数 HUD，换目标/超时清零；位置三档（准星下/左上/右上）+ 彩虹色 |
| `StrongholdFinder - FDPClient` | FDPClient | 末影之眼抛出方向三角定位要塞，画射线/预测框并播报坐标；夹角阈值可调 |
| `NoBooks - FDPClient` | FDPClient | 拦截 MC\|BOpen 强制开书包，可选关闭可写书/告示牌编辑界面 |
| `InventoryTracker - FDPClient` | FDPClient | 背包增/删/换/数量变化的彩色滚动日志，按寿命淡出，位置可拖动 |

### 配套改动

- `ProjectionComponent` 新增公开静态方法 `point(x, y, z)`：把世界坐标投影成屏幕坐标，
  供没有实体引用的标记（下线点 / 要塞预测）画名牌；复用既有 GLU + 相机偏移逻辑，
  深度 [0,1) 过滤与 ScaledResolution 换算与原 `e(Entity)` 一致。

### 实现说明

- LogoffSpot / StrongholdFinder 的名牌走 Render2D + `ProjectionComponent.point`（原 FDP 用 3D 名牌，
  这里改成屏幕投影绘制，避免引入 3D 字体 billboard 代码）。
- StrongholdFinder 的实体扫描每 2 tick 一次（末影之眼稀少，无需逐帧）；三角定位数学与原版一致。
- NoBooks 用 PreUpdate 检查 currentScreen 替代 FDP 的 ScreenEvent（本项目无该事件）。
- InventoryTracker 用 `DragValue` 替代 FDP 的 X/Y 整数（与本项目 HUD 一致、可拖动）；
  文本含 § 颜色码，本项目的 FontRenderer 已支持。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 869 / 869（+5），0 重复注册、0 重复 import |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.2.jar`，md5 `5a7dd9a7840abc2cc9597d357183085b` 与 build jar 一致，jar 内 `VERSION=B7.2`，旧 B7.1 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 五个模块游戏内行为均**未验证**：LogoffSpot 需第二名玩家下线；ComboCounter 需连续命中；
  StrongholdFinder 需真实抛眼且两次方向夹角足够；NoBooks 需服务端开书包；InventoryTracker 需背包变动。
- StrongholdFinder 用末影之眼**初始 motion** 近似抛出方向（与 FDP 一致），眼飞行中受重力/碰撞影响，
  远距离预测会有偏差；夹角过小时会提示而非给出错误坐标。
- LogoffSpot 把「超出追踪距离」也视为消失（与 FDP 一致），可能把走远的玩家误标为下线点。
- `ProjectionComponent.point` 依赖渲染帧留下的 GL 矩阵，在 Render2D 调用安全；若未来在其它线程调用需重新评估。

## B7.1 — FDPClient 三模块移植（HoleESP / GUICloser / NoEntityInteract）

新增参考源：`ExternalSources/FDPClient`（GitHub SkidderMC/FDPClient，GPL-3.0，1.8.9 Forge，
LiquidBounce legacy 内核，Kotlin）。按项目规矩只读逻辑、独立重写；破解/盗版源码未使用。

### 新模块（3 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `HoleESP - FDPClient` | FDPClient | 扫描附近四壁封闭、上方两格空、向下够深的安全坑并画框；1x1 红、纯基岩绿、1x2 青；横纵范围 / 最小深度 / 仅基岩 / 上限可调 |
| `GUICloser - FDPClient` | FDPClient | 容器界面打开 N ms（默认 200）后自动关闭，用来对付反挂机菜单；可包含背包、可打印标题；Mode = All / Matches / Contains + 逗号分隔正则 |
| `NoEntityInteract - FDPClient` | FDPClient | 取消对村民 / 物品展示框 / 盔甲架 / 其他实体的右键交互包（只拦 INTERACT 与 INTERACT_AT），可选仅潜行时生效 |

实现说明：
- HoleESP：FDP 每 tick 全量扫，这里改为**每 10 tick 扫一次**（2 秒）并限制 96 个；用 `isBlockLoaded` 守卫避免扫描时同步加载区块；换世界清空结果。
- GUICloser：本 jar 里 `GuiChest.lowerChestInventory` 是 **private**（FDP 的 MCP 名假设不成立），标题读取改为一次性反射 + 类名兜底；`Matches` 用正则全匹配、`Contains` 用正则查找，非法正则回退为普通包含匹配。
- NoEntityInteract：发包层取消，客户端仍会播放一次右键动画但服务端不响应（FDP 原版行为一致）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 864 / 864（+3），0 重复注册、0 重复 import |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.1.jar`，md5 `fdbd152e68225c21c4e30c37373deaf0` 与 build jar 一致，jar 内 `VERSION=B7.1`，旧 B7.0 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 三个模块的游戏内行为均**未验证**：HoleESP 需要在包含基岩/黑曜石坑的地形观察；GUICloser 需要真实容器与反挂机菜单；NoEntityInteract 需要村民/展示框/盔甲架。
- HoleESP 的「可站立」判定用 `Block.isReplaceable` 近似（未考虑水/岩浆/台阶等特殊地形），与原版 FDP 相同；10 tick 扫描延迟意味着刚挖出的坑最多 0.5 秒后出现。
- GUICloser 的标题反射依赖 `lowerChestInventory` 字段名，若上游替换 jar 需重新核对（失败会自动回退类名，不影响关闭逻辑）。
- NoEntityInteract 开启 Others 会拦下所有非白名单实体，坐骑/马凯交互也会被吞，默认关闭。

## B7.0 — 全面深度查修（四区并行审计）

大版本进位。用 4 个只读审计代理并行扫 combat / movement+player / render / 核心组件与工具，
共报告 32 条线索，逐条读源码复核后修复 **28 处**，其余 4 类属架构级重构（见风险）暂缓。
本轮不加模块，注册数不变。

### 战斗（8 处）

- **WatchdogTPAura 每 tick 把坐标上报成 (0,0,0)**：非 blink 分支直接改 PreMotionEvent 的 pos，而事件坐标就是出站 C03 的实际位置——启用后玩家会被"传送到世界原点"。已删除该分支的坐标改写。
- **DelayVelocity NPE**：到期包在同一 tick 全部取走后 `peekFirst()` 为 null 仍取 `.ts`。已加空队判断。
- **Duplicate Name Check 把所有人（含自己）标成 Bot**：`anyMatch` 未排除目标自身，条件恒真。已补 `!=` 判断。
- **Colour Check 开关跑的是 Duplicate Unique ID 检查**：复制粘贴错误，`ColourCheckAntiBot` 从不运行。已改为正确类并补 import。
- **ClickerMimic**：S0B 动画包对已卸载实体 `getEntityByID(...).getName()` 直接 NPE（Netty 线程）；`recordedDelays` 跨线程读写。已加世界/实体判空并改 `ConcurrentHashMap`。
- **ThrowableAura 的 Through Walls 判断反向**：开启时排除看不见的目标、关闭时完全不判墙。已与 BowAura/AutoRod 统一。
- **WatchdogCriticals 状态泄漏**：改写的 `stepHeight=0.1/crd=true` 在窗口内关模块/切模式/换世界时无人复位，玩家永久上不了台阶。已补 `onDisable` 复位。
- **AntiKnockback / FakeLag Delay 队列线程不安全**：Netty 线程 add、主线程 poll/iterate，普通 LinkedList。已改 `ConcurrentLinkedQueue`。

### 移动 / 玩家（8 处）

- **Scaffold 计时器残留**：开启时写全局 `timer.dzD`，关闭不复位，整局停在加速档。已在 `onDisable` 置 1.0（并放在最前，避免玩家为空时被跳过）。
- **Watchdog Jump Sprint 关闭时把计时器留在 0.5/0.33**：收尾发包用的临时倍率未还原。已在 `onDisable` 末尾复位。
- **NoFall「Watchdog Packet」把全局减速锁死在 0.5**：该模式原来没有任何复位路径。已补模式 `onDisable` 复位。
- **Flight.onDisable 先解引用 theWorld 再复位 timer**：切服/主菜单时异常会吞掉复位。已把 timer 复位提到最前并给 dragon 分支加世界判空。
- **Breaker 压包队列**：`onEnable` 先 `clear()` 再 `forEach(receive)`，上一轮压住的击退包被静默丢弃；队列本身 ArraList 跨线程。已改为先补发后清空 + `ConcurrentLinkedQueue`。
- **TargetStrafe 强制第三人称不复位**：关闭模块后视角永远卡在 F5；换世界还会覆盖玩家手动开的视角。已补 `onDisable` 还原，换世界只在"自己强制过"时还原。
- **WatchdogBlink 队列只进不出**：每 tick 生产 1 条、每 interval tick 只释放 1 条，队列随时间线性增长。已改为每 interval 释放 interval 条（保持恒定滞后）。
- **FastBreak 两个滑条显示条件写反**：Percentage 模式显示 Ticks 滑条、反之亦然，调参无效。已对调。

### 渲染（5 处）

- **药水 id 越界会让 HUD 每帧崩**：`Potion.potionTypes[id]` 只判 null 不判上界，而 S1E 包可带任意 id（数组只有 32 项）。已给 `PotionHUDBase`、`ModernInterface.drawPotionIcon`、`ItemUtil`（物品 NBT 药水）加边界与 null 检查。
- **三个 Interface 布局在公共线程池写渲染字段**：Classic/Modern/Wurst 的 TickEvent 把 scoreboard 名称宽度等写操作丢进 `aMR`，渲染线程同时读取。已改为同步执行（渲染线程内完成）。
- **JumpCircles 每顶点分配**：每顶点 new `double[]`，360 顶点/圈。已内联三角函数计算。
- **CreidaInterface 每帧 3 次 `new SimpleDateFormat`**：三个 pass 各建一次，且 `thePlayer` 无判空。已改为每秒缓存的时间串 + 统一标题文本 + 判空。
- （视觉余项：HotBar/KeyStrokes 等每帧 1–2 个 Vector2d、NameTags 三模式每帧全量实体过滤，属性能项，暂缓。）

### 核心 / 组件 / 工具（7 处）

- **UserLookupComponent 三线程裸 HashMap/ArrayList**：后端线程写、Netty 线程与主线程同时迭代。已改 `ConcurrentHashMap` + `CopyOnWriteArrayList`。
- **ProjectionComponent 投影表竞态**：`hK` HashMap 在渲染线程 put、公共池线程迭代并 clear。已改 `ConcurrentHashMap`，`hL` 快照改 `volatile`。
- **PingSpoofComponent 后台线程写通知队列**：线程池回调直接调 `NotificationComponent.a`，队列非并发。已改 `addScheduledTask` 回主线程。
- **ServerPingCallable 连接异常时 Socket 泄漏**：每 10 秒一次的 ping 探测可能漏文件描述符。已改 finally 关闭。
- **RotationUtil 平滑循环可能一次都不执行**：低 FPS 时循环上限可为 0，角度跳过敏感性对齐。已加下限 1。
- **ServerUtil.vm()/nS() 缓存更新分支固定返回 false**：服务器识别结果首次调用恒为错误值。已改为返回缓存结果。
- **ServerUtil.vn() 在 Netty 线程做磁盘/世界读取**：原实现每秒一次完整检测（读 /etc/hosts、扫脚下方块、偶尔 HTTPS）。已加 10 秒节流（同一服务器）；同服切换仍立即刷新。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册、0 重复 import |
| 别名冲突扫描 | 0 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B7.0.jar`，md5 `b6d71bdae5fd9696d4b08910c708ae05` 与 build jar 一致，jar 内 `VERSION=B7.0`，旧 B6.9 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险 / 暂缓项（已确认存在，需专项重构）

- **BedPlates**：裸线程每 5 秒在非主线程读世界（range=200 时约 3200 万次 `getBlockState`），会与区块加载竞争并产生卡顿尖峰。正确做法是主线程分片扫描，属重构级改动，本轮未动。
- **AutoStuck**：后台 Executor 线程直接读世界做落点搜索。同样需要改主线程分片。
- **ChatImageManager**：聊天图片缓存无上限、只增不减（每张 ≤10MB），长时间运行显存/堆会涨。需加 LRU + 换世界清理。
- **NameTags 三模式 / M2DESP**：每帧 `TargetComponent.b` 全量流式过滤实体，未做 B6.6 式节流。
- 以上战斗/移动模块均为**行为级修复但未实机验证**：Watchdog 系模块需要对应服务器才能观察；计时器复位建议进游戏确认「开关模块后速度恢复正常」。

## B6.9 — 本地化完整性审计

本轮不加模块。扫描全部 Java 源码引用的本地化键（`module.*` / `command.*` / `ui.*` 等），
与 `axtroxx/text/*.properties` 对照，补上全语言缺失的条目；顺带校验了声音名合法性。

### 修正

- **两个本地化键在所有语言包都不存在**，GUI/命令帮助会直接显示原始键名：
  - `command.title.description`（`.title` 命令说明）
  - `module.player.polardetector.description`（PolarDetector 模块描述）
  已在 `en_US.properties` 与 `zh_ZH.properties` 补齐中英文条目。其他语言缺失这两键时按设计回退英文。

### 审计结果

| 检查项 | 结果 |
|---|---|
| 源码引用的本地化键 | 352 个 |
| en_US 缺失键 | 修复前 2 个 → 修复后 0 |
| 各语言键数 | en_US 404 / zh_ZH 392 / fr_FR 312 / es_ES 314 / tk_TK 327 / pl_PL 187 / ru_RU 187 / sv_SE 183（非英语缺条目按设计回退英文，未逐条翻译） |
| 声音名合法性 | `playSound("...")` 共 4 个名字（`mob.cat.meow` / `note.pling` / `random.anvil_land` / `random.orb`），全部存在于 `sounds.json`（251 个事件） |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.9.jar`，md5 `eedc62a76bc1278f3971dca3265a2b68` 与 build jar 一致，jar 内 `VERSION=B6.9`，旧 B6.8 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 新补的两条中文描述为意译；未实机在 zh_ZH/GUI 里核对显示效果。
- 非英语语言包回退英文属于既有设计；若需要完整本地化，需要按 352 个键逐条补齐翻译。

## B6.8 — 配置读取/写入健壮性

本轮不加模块。用「损坏配置」实测 + 代码审计，修复配置系统的两处真实缺陷。

### 修正

- **损坏配置会让进世界的主线程抛异常**：`ConfigFile.te()` 原来只捕获 `IOException`，Gson 对截断/手改坏的 JSON 抛的是 `JsonSyntaxException`（RuntimeException），会一路抛到调用方——`ConfigManager.tn()` 由 `Client.reload()` 在进世界时调用，属于高影响路径。现在解析/应用统一兜底，异常视为「加载失败」返回 false，不再向上抛。同时把读文件改为 try-with-resources，异常路径也会关闭句柄。
- **写配置可能留下半截 JSON**：`write()` 原来直接覆盖目标文件，进程中途被杀/崩溃会把旧配置一起写坏（正是上一条的诱因）。现在先写 `<name>.json.tmp`，再用 `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)` 原子替换；文件系统不支持原子移动时退回直接覆盖。写失败改为兜 `Throwable` 并返回 false。

### 实测记录

| 测试 | 结果 |
|---|---|
| 主菜单 + 损坏 `latest.json`（修复前） | 35 秒正常到主菜单，未抛异常——`tn()` 只在 `Client.reload()`（进世界/登录菜单）触发，主菜单测不到该路径 |
| 主菜单 + 损坏 `latest.json`（修复后） | 同样 35 秒正常，无异常 |
| 配置恢复 | 测试前备份、测试后已还原 `run/Axtroxx/configs/latest.json`，无 `.tmp` 残留 |
| 进世界触发 reload | **未验证**（无人值守无法自动进世界），结论基于代码路径分析 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.8.jar`，md5 `cd483b0b8bd8f7466d8c70cd85efd75d` 与 build jar 一致，jar 内 `VERSION=B6.8`，旧 B6.7 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 原子替换依赖 `ATOMIC_MOVE`；macOS APFS 实测路径在启动回归中未覆盖写操作，仍未验证。
- 配置写盘仍是异步线程，与退出保存并发写的可能性与旧行为一致。
- 若用户手工把 JSON 根改成数组等非对象结构，现在会安全地视为加载失败，但界面不会有提示（与旧行为「静默失败」一致）。

## B6.7 — 配置落盘一致性

本轮不加模块。起因是启动性能审计（结论见下），顺带发现一个配置持久化不一致。

### 修正

- **风格化 ClickGUI 关闭不保存配置**：只有主 `ClickGUI` 的 `onDisable` 会写 config；通过
  `ClickGUI - Vape/LiquidBounce/Zen/Raven/Myau/Onyx/Expo/Loftily` 八个独立入口打开的界面
  （`ClientClickGuiModule`）以及 `ClickGUI - Vision` 关闭时都不写盘——改了设置后如果客户端崩溃，
  这期间的改动会丢。现在两处 `onDisable` 与主 GUI 一样异步落盘。

### 启动性能审计结论（本轮无代码改动）

| 检查项 | 结果 |
|---|---|
| `FontManager.a(size, weight)` | 按字号+字重缓存 `FontRenderer`（HashMap），861 个模块重复取字体不会重复创建 |
| `Localization.ce` | 首次调用一次性 populate，之后纯 map 查找 |
| 模块构造器重活（I/O、ImageIO、线程） | 仅 Spotify / ProximityVoiceChat / Nuker 在**启用时**创建线程，构造期无 |
| 启动 35 秒耗时 | 主要来自 LWJGL/OptiFine/资源加载与 861 模块实例化，未发现可安全优化的集中热点；不做猜测性改动 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.7.jar`，md5 `7ddb42a1ada0d39e3467115ec0bda27a` 与 build jar 一致，jar 内 `VERSION=B6.7`，旧 B6.6 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 落盘动作走固定线程池异步执行，与游戏退出时的保存可能并发写同一文件（主 GUI 已运行多轮无报告，风险与旧行为同级）。
- 未实机验证「打开 Vape 界面 → 改设置 → ESC → 检查 configs 文件时间戳」这条链路。

## B6.6 — 渲染模块实体扫描节流

本轮不加模块。扫描出 5 个在渲染事件里每帧全量遍历 `theWorld.loadedEntityList`
且没有节流的模块——低配机上实体多时这是实打实的帧率开销。统一改为
「过滤结果每 N 帧重建一次，坐标/包围盒仍逐帧读取」：方框和雷达点的位置依旧平滑，
只是不再每帧扫全量实体表。

### 修正

| 模块 | 原来 | 现在 |
|---|---|---|
| `ItemESPBase`（8 个 ItemESP 变体共用） | 每帧遍历全实体表 + `ItemUtil.useful` 判定 + 距离过滤 | 每 5 帧重建 128 上限的掉落物列表 |
| `TNTTimerRaven` | 每帧全实体表找 TNT | 每 4 帧重建 TNT 列表，引信逐帧读 |
| `HiderESP` | 每帧全实体表找下落方块 | 每 4 帧重建列表 |
| `RadarBase`（8 个 Radar 变体共用） | 每帧全实体表 | 每 5 帧重建生物列表，圆点位置逐帧读 |

实现细节：
- 重建时做类型/距离过滤；绘制时仍检查 `isDead` 与 `worldObj`，避免使用被移除的实体。
- 空列表同样按间隔重建（没有用「空则每帧重建」的写法，否则空世界等于没节流）。
- 玩家/怪物开关仍在绘制阶段过滤，切换即时生效，不需要等缓存刷新。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.6.jar`，md5 `c1111cc66158446e87d4b12f631d9a9a` 与 build jar 一致，jar 内 `VERSION=B6.6`，旧 B6.5 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 收益未实测（无法在无人值守下量 FPS）；逻辑上把每帧 O(全部实体) 降到平均 O(全部实体)/4–5。
- 缓存期内新生成的实体最多延迟 4–5 帧出现；实体移出范围最多残留 4–5 帧（绘制前的 isDead/world 检查兜底，不会用到已移除实体）。
- 其余 13 个遍历 `loadedEntityList` 的文件属于战斗 aura/瞄准类，目标选择对实时性敏感且有自身冷却，本轮不动。

## B6.5 — 命令参数与长局状态泄漏修复

本轮不加模块。扫描命令系统、配置与常驻组件的输入解析和 per-player / per-effect 状态，修掉真实缺陷。

### 修正

- **`.clip` 参数非数字会抛异常**：`Double.parseDouble` 直接作用于玩家输入，输入 `.vclip abc` 会在命令分发层被兜住但控制台打堆栈、玩家无反馈。现在解析失败提示命令用法（`.error()`）。
- **`.title` 时间参数非数字同理**：`Integer.parseInt` 三个参数无兜底，已改为解析失败提示用法。
- **ItemAlerts 跨服状态泄漏**：`heldAlerts / armorAlerts / invisibleAlerts` 只在「不再持有该物品」时移除；玩家手持钻石剑退服/死亡后条目永久残留（持有旧 EntityPlayer 引用，长局跨服缓慢增长）。现在每 10 tick 清扫死亡与不在当前世界的条目。
- **PotionExtender 效果键泄漏**：`HashMap<PotionEffect, StopWatch>` 以实例为键，喝药/被刷新时新的 `PotionEffect` 实例会留下旧键，长时间对局持续增长。现在每次 PreMotion 先把不在生效列表里的陈旧键清掉；同时补上事件入口的玩家/世界判空（红线要求）。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.5.jar`，md5 `59f1a8151acb34595973d85bbc1bab69` 与 build jar 一致，jar 内 `VERSION=B6.5`，旧 B6.4 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 命令修复只改错误提示路径，未实机输入非法参数验证。
- ItemAlerts 清扫按 `worldObj != theWorld || isDead` 判定；维度切换时实体仍属原世界对象，下一轮清扫会把它们移除，之后重新检测会重新提示（符合预期）。
- PotionExtender 的键清扫依赖 `getActivePotionEffects()` 的实例身份；如果上游替换 jar 后行为变化，需要重新核对。模块本身的「延长药效」玩法逻辑未改动、未实机验证。

## B6.4 — GUI 数值输入控件修复

本轮不加模块，继续 ClickGUI 审计，修掉数值输入相关的真实缺陷。

### 修正

- **Enter 提交数值会崩**：`NumberValueComponent` 的文本框允许输入 `.` 和多个小数点，按 Enter 直接 `Double.parseDouble` 会抛 `NumberFormatException`（打字过程中很容易触发）。现在解析失败回退默认值。
- **Enter 可输越界值**：同一处解析后不检查 min–max，手动输入 9999 会让模块拿到超出滑条范围的值（大多数模块按范围假设写逻辑）。现在统一钳制到 min–max，并按 `decimalPlaces` 取整，与拖动滑条的精度一致。
- **Bounds 双值同样问题**：`BoundsNumberValueComponent` 的 Enter 提交存在相同的非法解析（`1.. 2` 之类）与越界问题；另外没有校验「上界 < 下界」。现在解析失败回退默认值、钳制范围、上下界反了就交换。
- **滑条进度除零**：两个组件的 `pU()` 都直接除以 `max − min`，min == max 时结果是 NaN，滑条位置会错乱。与 B4.2 修过的 Vision 滑条同类问题，已加保护。
- **窗口式 GUI 命中坐标未换算主题缩放**：`WindowClickGui.mouseClicked` 用原始鼠标坐标对比设计坐标的命中区，主题 scale ≠ 1 时页签/卡片点击会错位（当前窗口主题都是 1.0，属于潜在缺陷）。已按基类一致换算。
- 清理 `drawValueRows` 里无意义的 `y += 0.0;` 死代码。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.4.jar`，md5 `9c9885e55e83362c92973e165dd30093` 与 build jar 一致，jar 内 `VERSION=B6.4`，旧 B6.3 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 输入控件改动**未实机点击验证**：需要在 Modern GUI 里覆盖「输入 1.2.3 回车」「输入 9999 回车」「Bounds 输入倒序」三个场景。
- 数值钳制只作用于 GUI 手动输入路径；模块代码里直接调用 `Value.n()` 不受影响（保持原有语义）。

## B6.3 — ClickGUI 关闭与状态一致性修复

本轮不加模块，审计 49 个 ClickGUI 相关文件，修掉 3 类真实缺陷。

### 修正

- **Dropdown 模式关界面后模块卡在开启态**：`DropdownClickGUI` 的 `onGuiClosed` 只重置滚动状态，ESC 关闭界面后 `ClickGUI` 模块仍然启用——再按一次键只会「关闭」它而不是重新打开。现在 `onGuiClosed` 统一停用模块（与风格化界面一致），下次按键直接打开。
- **ClickGUI 键在任意界面都会关掉当前界面**：`onGuiKey` 只比较键码就 `displayGuiScreen(null)`，在聊天/背包里按同一键会把聊天或背包关掉。现在只在当前界面是客户端自己的四种 GUI（Modern / Dropdown / 风格化 / Vision）时才响应。
- **风格化与 Vision 界面被外部关闭时模块不退出**：`StyledClickGui` / `VisionClickGui` 只有走 `close()`（ESC 或 X）才会回调 `onClose`（disableSelf）；用按键路径或外部 `displayGuiScreen(null)` 关闭时界面没了、模块还开着。两个基类补上 `onGuiClosed` → 幂等回调 `onClose`。
- **Panic/按键关闭留下空壳界面**：`ClickGUI.onDisable` 之前只关闭风格化界面，Modern/Dropdown/Vision 打开时被强制停用会留下一个没有监听器的界面。现在四种界面都会被收掉。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.3.jar`，md5 `a61185603c84550af48a9a5b88a87350` 与 build jar 一致，jar 内 `VERSION=B6.3`，旧 B6.2 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 关闭路径改动**未实机点击验证**：需要进游戏分别用 ESC、按键、Panic 关闭四种界面观察模块状态与配置保存。
- `onGuiClosed` 会回调 `onClose`，各入口的 disableSelf 均已确认幂等；如果未来新增非幂等的 onClose 回调，需要留意重复执行。
- `ClickGUI.onGuiKey` 的界面白名单是硬编码的四种；新增 GUI 入口时要同步加入，否则按键关闭对新界面无效。

## B6.2 — HUD 每帧分配整治 II

本轮不加模块。延续 B6.1 的热路径清理，把上一轮扫描出的 HUD 变体逐个处理：
常量色静态化，动态色按「取整值变化」缓存，热路径重复查模块改缓存。

### 修正

| 模块 | 问题 | 改法 |
|---|---|---|
| `TargetHUDBased`（TargetHUD 三种布局共用底座） | 每帧 5 次 new Color + 每帧线性查 KillAura | 颜色静态化；KillAura 实例字段只查一次 |
| `IndicatorsBase` | 每实体每帧 2~4 次 new Color | 底色/护甲色静态化；血量色按 1/32 量化缓存（33 个桶） |
| `M2DESP` | 每实体每帧 3 次 new Color(0,0,0,180) | 静态 BLACK_180 |
| `BedTracker` | HUD 每帧 4 次 new Color | 4 个静态常量 |
| `RueSessionStats` | 每帧 3 次 new Color(255,255,255,200).getRGB() | 预计算 int 常量 0xC8FFFFFF |
| `Spotify` | 每帧 5 次纯白 new Color | 白/半透明白改 int 常量 |
| `ModernTargetInfo` | 每帧 new Color(255,255,255)/(164,164,164) | Color.WHITE + 静态灰 |
| `ModernNameTags` | 每帧 new Color(255,30,30,235) | 静态 BOOST_RED（随主题变 alpha 的红色保留动态） |
| `NametagsBase` / `PotionHUDBase` / `BreakProgressRaven` | 每帧各 1 次背景色 new | 静态常量 |
| `WatermarkBase` | 每帧 new Color(0,0,0,120).getRGB() | int 常量 0x78000000 |
| `ClassicInterface` | 每帧 new 4 个坐标色数组元素 | 静态 Color[]（只读） |
| `HiderESP` | new Color(255,255,255) 包装 ColorUtil.withAlpha | 直接用 Color.WHITE |

说明：血量渐变、TNT 引信、进度条填充等真正随状态变化的颜色保留动态计算（已量化缓存的除外）；
渲染工具只读取 Color，不会修改实例，静态共享安全。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.2.jar`，md5 `2b1b5b9579e27d5bc554367d6b1b9ec9` 与 build jar 一致，jar 内 `VERSION=B6.2`，旧 B6.1 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 收益仍是 GC 压力级别，未实测 FPS。
- 血量色量化后同一桶内的颜色由首个进入该桶的血量决定，误差 ≤ 3 RGB，肉眼不可辨。
- `ClassicInterface` 的坐标色数组改为共享实例；若未来有人修改数组元素会影响所有帧，当前代码只读。

## B6.1 — 核心复查 + 热路径分配整治

本轮不加模块。核心类（EventBus / Module / Value）逐行复查未发现新缺陷：
EventBus 已是并发容器 + 每监听器 try/catch（B4.21/B4.43 的修复仍在），
Module.setEnabled 的异常兜底（B4.12）也完好。本轮修的是渲染热路径与状态残留。

### 修正

- **Radar 每帧分配**：雷达底盘 3 个颜色和每实体圆点颜色原来每帧 new（实体越多分配越多），改为 5 个 `static final` 常量复用；渲染工具只读 Color，不会改内部状态，共享安全。
- **LowHpTint 每帧分配**：透明度渐变动画每帧都 new Color，改为仅当取整后的透明度变化时才重建实例（渐变动画下每秒最多几十次，远低于每帧 60 次）。
- **WatchdogTPAura 每帧分辨率**：Render2D 监听里 `new ScaledResolution(aEg)` 改为复用 `event.getScaledResolution()`。
- **AutoRod 换世界状态残留**：新增 `WorldChangeEvent` 清理——切服/换维度时还原被接管的槽位并清空切槽、甩竿、旋转计时状态，避免把旧世界的槽位还原带到新世界。
- **ReachDisplay 换世界残留**：换世界清空上次命中距离，不再在新服务器显示旧服的 reach。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.1.jar`，md5 `9decf14ae9cb794ffd12c9f9815d62a0` 与 build jar 一致，jar 内 `VERSION=B6.1`，旧 B6.0 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 热路径收益属于「减少 GC 压力」级别，无法在无人值守下量化 FPS 变化，未实测。
- 其余 HUD 变体（ModernTargetInfo、Creida*Interface、SessionStats 等）仍有每帧 3–7 次 Color 分配，按需启用时影响有限，留待专项优化。
- AutoRod 的 WorldChange 清理会还原槽位；如果玩家恰好在换维度瞬间手动切了下标，可能被切回一次，可接受。

## B6.0 — 查修专场（包监听判空 + 配置默认值 + 热路径缓存）

大版本进位：本轮是一次跨模块的统一缺陷修复，没有新模块。

### 修正

- **包监听器空指针（73 处、72 个文件）**：全量扫描发现 73 个 `PacketSendEvent` / `PacketReceiveEvent` 监听器在解引用 `aEg.thePlayer` 前没有判空，切服/退服瞬间包仍在 Netty 线程派发时会 NPE（被事件总线吞掉但会打日志）。已按项目红线「每个事件入口必须判空」统一补上早退守卫；事件总线对每个监听器都有 try/catch，修复后行为在玩家为空时从「抛异常被吞」变为「静默跳过」。
  - 修复过程记录：第一版批量脚本因文件内存在「只声明不赋值」的 `Listener` 字段，箭头匹配漂移到其他类型的 lambda（甚至 BooleanValue 的 lambda），被编译错误拦下；已回滚 38 处误插，改为按「字段名 → 声明类型」精确匹配后重插 102 处（含构造函数里赋值的监听器），并用脚本复核：0 个包监听体在引用 thePlayer 时缺守卫、0 处守卫落在非包监听的 lambda 里（剩余 6 处历史守卫为旧代码原有，保留）。
- **KillAura `Box Mode` 默认值错误**：模式只有 Above/Full，默认却写成 `"Ring"`（从 Target ESP Mode 复制的笔误），运行时会静默回退到第一个模式。已改为 `Above`，行为不变、语义归位。
- **Teleport 默认值名不存在**：模式只有 MiniBlox / Watchdog BedWars，默认却写 `"Vanilla"`，一直靠回退到第一个模式工作。已显式改为 `MiniBlox` 并注释说明。
- **Breaker 每帧两次线性查模块**：`onRender3D` 每帧 `Client.a.g().c(FastBreak.class)` 两次，违反热路径红线；改为实例字段只查一次并缓存，随后复用。
- **AutoRod 甩竿失败卡槽**：钩子 250ms 内未生成（服务端拒绝/丢包）时槽位会一直停在鱼竿上，现在超时自动还原原槽。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（无增删），0 重复注册、0 重复 import |
| Java 文件数 | 2118 |
| 别名冲突扫描 | 0（脚本解析全部已注册模块的 `aliases`） |
| NumberValue 默认值越界 | 0 |
| ModeValue 默认值不存在 | 0（本轮修掉最后 2 处） |
| 包监听器判空覆盖 | 引用 thePlayer 的包监听体 0 个缺守卫 |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B6.0.jar`，md5 `1f708d414ec6454becea497495f9c232` 与 build jar 一致，jar 内 `VERSION=B6.0`，旧 B5.9 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 批量判空只在编译与启动层面验证；个别模块是否依赖「无玩家时也处理包」的行为无法逐一确认——本项目此前全部没有守卫（走 NPE 被吞），因此守卫属于更安全的等价路径。
- 静态扫描的守卫归属是文本级分析，不是 AST；已用「包监听体全覆盖 + 非包 lambda 零新增」双向复核，但极端嵌套写法仍可能漏判。
- `Box Mode` / Teleport 的默认值修正不改变运行时行为（此前均回退到同一模式），但会改变 GUI 首次显示的语义正确性。
- Breaker 缓存字段在模块重载后仍指向同一单例（模块管理器不会重建实例），不需要失效逻辑。

## B5.9 — 查修专场（HackerDetector 判定 + AutoRod 状态残留）

本轮不加模块，修 B5.5 / B5.7 记录的两个真实问题。

### 修正

- **HackerDetector 挥手误报（根因修复）**：角度检测原来跟随整体 5 tick 降频，阈值 50° 却是按单 tick 瞬转设计的；正常快速转身 5 tick 累计轻易超过 50°，导致误报。现在角度检测逐 tick 执行（每 tick 每玩家一次减法，负担可忽略），NoFall / Motion 保持 5 tick 采样。聊天侧仍有 10 秒同类冷却。
- **HackerDetector NoFall 漏报**：旧逻辑只在 `fallDistance` 恰好归零时判定；落地后立刻起跳会让采样点落在 0~1 之间，漏报。改为记录上一样本的下落值，`>3 格 → 回落 ≤1 格` 即触发，覆盖面更全。
- **HackerDetector NoFall 误报面收窄**：排除水中、岩浆、梯子、蜘蛛网之外，新增软着陆判定（脚下是粘液块/干草垛/蜘蛛网时本来就不掉血），通过 `isBlockLoaded` 守卫后读脚下方块；已用 javap 确认 `Blocks.slime_block / hay_block / web` 在此 jar 中可用。
- **AutoRod 鱼竿状态残留（真实 bug）**：玩家本来就手持鱼竿（没有切槽）时，钩子射出后 `restoreSlot()` 只在 `switchBack != -1` 分支里调用 `stopUsingItem()`，导致鱼竿一直处于 using 状态，拖慢移动且无法正常攻击。现在无论是否切过槽都结束使用状态，切槽还原只在真的切过时执行。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861（本轮无增删），0 重复、0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B5.9.jar`，md5 `b90ccae91d1ead66a0c2739eb75809e7` 与 build jar 一致，jar 内 `VERSION=B5.9`，旧 B5.8 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 两处修复的游戏内效果均**未验证**：Falling 检测需要第二名玩家执行 NoFall/软着陆，鱼竿状态需要真实甩竿。
- NoFall 仍基于客户端可见数据，以下场景依然可能误报：服务器插件造成的位置回拉、载具/床等非常规落点；也依然可能漏报：作弊者在空中重置位置、不产生 fallDistance 回落的 NoFall 变种。
- 铁砧/史莱姆块等碰撞后的位移属于客户端预测，极端网络抖动下软着陆判定可能失效。

## B5.8 — AntiHunger + ExtraControls + LowHpTint

### 新模块（3 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `AntiHunger - MoonLight` | MoonLight | Float：把出站移动包的 onGround 抹成 false；No Sprint：每 tick 置空服务端疾跑标记促使重发 START_SPRINTING，两项都用于减少饥饿消耗 |
| `ExtraControls - Evergreen` | Evergreen | 游戏中按 LAlt 丢弃当前手持物品的整组，按下沿触发，界面/聊天打开时不响应 |
| `LowHpTint - Evergreen` | Evergreen | 血量低于阈值（默认 5）时全屏淡色警示，血量越低越浓，平滑过渡；与 DamageTint（受击瞬间闪红）互补 |

实现说明：
- AntiHunger：混淆名已用字节码核实——C03 的 onGround 是 `aO`（C04 构造器把 boolean 参数写进该字段），EntityPlayerSP 的 `serverSprintState` 是 `bjz`（onUpdate 里 START/STOP_SPRINTING 同步用它做比较）。MoonLight 原版误用 `EntityFlying` 判断，这里直接按 `C03PacketPlayer` 处理。
- ExtraControls：Evergreen 注册自定义 KeyBinding，本项目不自建按键体系，改为 PreUpdate 轮询 `Keyboard.KEY_LMENU` + 按下沿检测，效果等价；开任意界面时跳过，避免聊天里按 Option 丢东西。
- LowHpTint：Evergreen 用自带晕影贴图（`tintshape.png`），这里不搬资源，改为整屏半透明色 + 原版浓度公式（低于阈值基础浓度 2/阈值，血量归零升至 1），观感近似。

### 本轮排除（已核实）

- `MotionBlur`（LeaderClient/MoonLight）依赖 Mixin `IShaderGroupAccessor` 和 shader json 资源，不可直接移植。
- `Atmosphere`（MoonLight）的时间/天气编辑与已有 `Ambience` 重复；世界色/雾依赖 Mixin 钩子。
- `NCPhase`（Spicy）与项目已有 9 个 phase 模块重复；`EnchantColor`（Spicy）是空壳，逻辑在它的 Mixin 里。
- `ToggleSprint`（WizClient）只是 HUD 文本，真实开关在自定义 MovementInput 里，且与 `Sprint` 系列重复。
- `BorderlessWindowed`（Evergreen）涉及 LWJGL2 Display 模式改写，macOS 上有 AppKit 崩溃风险（本项目为此专门打过 Display 补丁），暂不做。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 861 / 861，0 重复、0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B5.8.jar`，md5 `645a980cb9e7e6201ba8cbea569c9f67` 与 build jar 一致，jar 内 `VERSION=B5.8`，旧 B5.7 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 三个新模块的游戏内行为均**未验证**（需要真实饥饿消耗、物品栏、战斗场景才能观察）。
- AntiHunger 属于服务端状态欺骗：严格反作弊可能把「空中却在地面移动」或每 tick 重发的 START_SPRINTING 判定为异常包；与原版 MoonLight 行为一致，是否可用取决于服务器。
- LowHpTint 在 GUI 打开时仍会渲染（与原版一致），若觉得干扰可关闭模块。
- ExtraControls 丢弃整组不可撤销，误按时没有二次确认（与原版一致）。

## B5.7 — ReachDisplay + ContainerWalk + AutoRod

### 新模块（3 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `ReachDisplay - Evergreen` | Evergreen | 可拖动 HUD 显示上次命中的视线距离（视线与目标碰撞箱交点到眼睛的距离），3 秒无命中归零，两位小数向上取整与原版一致 |
| `ContainerWalk - Spicy` | Spicy | 开背包/箱子等界面（聊天除外）时用方向键转视角，配合 InvMove 开界面走位；Yaw/Pitch 速度可调 |
| `AutoRod - MoonLight` | MoonLight | 范围内有敌人时自动切鱼竿、静默转向目标、甩竿击退，钩子射出后切回原槽；Silent/Always 双模式，延迟、预判、隔墙、队伍可调 |

实现说明：
- ReachDisplay：攻击距离按 Evergreen 的算法复刻（碰撞箱按 `getCollisionBorderSize` 外扩后与视线求交），不用中心点距离，数值偏大时不虚高；渲染文本在命中时缓存，不在每帧拼字符串。
- ContainerWalk：原版挂 Render2D 按帧转（3°/帧），这里挂 PreUpdate 按 tick 转，默认 6°/tick、4°/tick 换算自 20tps；直写 `rotationYaw/rotationPitch` 并手动钳制 ±90°，避免翻面。
- AutoRod：MoonLight 的贝塞尔平滑旋转与 SpoofSlot 在本项目没有对应组件，旋转改走 `RotationComponent`（与 RodAimbot 一致：先转、下一 tick 再甩，保证服务端先收到朝向）；切槽用真实 `currentItem` + C09 同步；队伍过滤直接接入 B5.1 的 `TeamsExhibition.isSameTeam()`，是 Teams 首次用于选目标。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 858 / 858，0 重复、0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错 |
| 安装包 | `AxtroxxClient-B5.7.jar`，md5 `cdb1df97dd7db260a118164f955f4b2d` 与 build jar 一致，jar 内 `VERSION=B5.7`，旧 B5.6 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 三个新模块的游戏内行为均**未验证**：ReachDisplay 需要真实攻击目标、ContainerWalk 需要开界面实测、AutoRod 需要鱼竿与真实敌人。
- AutoRod 与 RodAimbot 同开时旋转会互相覆盖，建议只开一个。
- AutoRod 的 Silent 模式旋转对客户端相机不可见（走 RotationComponent），部分服务器若校验移动与朝向的关联可能察觉异常，未在真实反作弊环境验证。
- ReachDisplay 只反映「本客户端看到的」命中距离；服务器回拉命中时显示值可能高于实际生效距离。

## B5.6 — AutoAuthenticate + AutoWeapon + ItemCounter

### 新模块（3 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `AutoAuthenticate - MoonLight` | MoonLight | 收到 /login、/register 提示后按延迟（100–5000ms，默认 1000）自动发送密码；提示里出现几次密码占位符就重复几次密码，兼容 AuthMe 的 `/register <pass> <pass>` |
| `AutoWeapon - MoonLight` | MoonLight | 发出攻击包瞬间切到快捷栏伤害最高的剑（基础伤害 + 锋利 1.25/级），同步 C09 后重发攻击；Keep Rod 默认开，持竿时不抢槽 |
| `ItemCounter - WizClient` | WizClient | 可拖动 HUD，图标 + 数字显示箭/金苹果/末影珍珠总数量，为 0 变红；三项独立开关 |

实现说明：
- AutoAuthenticate：此 jar 聊天包是混淆名 `c`（无 S02PacketChat）；包事件在 Netty 线程只记录命令（volatile），发送放主线程 PreUpdate；切世界/开关模块清空待发命令。原版把 "password" 和 "pass" 各数一遍会把一个占位符数成两次，这里优先数完整词 "password"，数不到再数 "pass"。
- AutoWeapon：原版用 `getAttributeModifiers` 取伤害，此 jar 部分物品取不到（AutoHotbar 已踩过），改用 `ItemSword.getDamageVsEntity()` + `EnchantmentHelper` 锋利等级。已用字节码确认 PacketSendEvent 在调用线程派发，攻击包来自主线程（clickMouse/KillAura），切槽安全；真改 `currentItem` + `syncCurrentPlayItem()`，不走会被重置的静默切槽。
- ItemCounter：原版只有箭和金苹果，补上珍珠并做成开关（BedWars/UHC 刚需）。数量每 5 帧重算，图标 ItemStack 只建一次，无每帧分配。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 855 / 855，0 重复、0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过（reservedNames / staleLiterals / mixedBoxMerge 全过） |
| 启动回归 | 35 秒到主菜单，0 SIGILL、0 Java 异常、0 [Event] 报错，仅历史 CTM 贴图与 GLSL 警告 |
| 安装包 | `AxtroxxClient-B5.6.jar`，md5 `d15b79b27dcee8c7c93990ed8d7b1efc` 与 build jar 一致，jar 内 `VERSION=B5.6`，旧 B5.5 jar 已删除 |
| 版本同步 | Client.VERSION / jar 文件名 / 版本 json / install.command / 安装说明.md / CHANGELOG 六处一致 |

### 风险

- 三个新模块的游戏内行为均**未验证**（无法自动进服务器）：AutoAuthenticate 需要真实登录服提示、AutoWeapon 需要真实攻击目标、ItemCounter 需要背包实物。
- AutoAuthenticate 的密码以明文存在配置文件里（与 MoonLight 一致），分享配置前注意删掉 Password 项。
- AutoWeapon 与 KillAura 同开时会在每次攻击前切剑，可能覆盖 AutoHotbar/手动选槽；与 RodAimbot 的冲突已由 Keep Rod 缓解，但收竿后的下一击仍会切剑。
- AutoWeapon 只按「基础伤害 + 锋利」排序，不计火焰附加/自定义 NBT 伤害（与 MoonLight 一致）。

## B5.5 — NoFluid + HackerDetector + ScaffoldCounter 性能修正

### 新模块（2 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `NoFluid - MoonLight` | MoonLight | 液体阻力补偿：水中水平速度 ×1.25、岩浆 ×2.0，接近陆地手感；不补偿垂直方向，避免水上悬浮 |
| `HackerDetector - MoonLight` | MoonLight | 5 tick 采样附近玩家，检测瞬转（>50° 且挥手）、非法 Pitch、NoFall（坠落标记后无伤落地）、可选 Motion；同类提示 10 秒冷却 |

说明：MoonLight 原版直接改写 `EntityLivingBase` / `World` 的液体判定，本项目没有对应 Mixin，因此 NoFluid 用速度补偿实现，属于近似而非 1:1。

### 修正

- `ScaffoldCounter` 之前每帧都在 850 个模块里线性查找 Scaffold，现改为只查一次；方块数量每 5 帧或换方块时才重算。

### 编译错误修复

- `EntityPlayer.rotationYaw` 在混淆 jar 里是 `pl`，HackerDetector 已改；ScaffoldCounter 补上 `Item` 导入。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 852 / 852，0 重复、0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 30 秒到主菜单，0 SIGILL、0 Java 异常 |
| 安装包 | `AxtroxxClient-B5.5.jar`，md5 校验与 build jar 一致，jar 内 `VERSION=B5.5` |

## B5.4 — 移动 / HUD / 安全 三模块

### 新模块（3 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `SaveMoveKey - MoonLight` | MoonLight | 关闭任意界面后按物理键盘状态恢复 W/A/S/D 与潜行，解决关背包后人物站住不动；Sprint 字段被混淆，未做猜测 |
| `ScaffoldCounter - MoonLight` | MoonLight | Scaffold 开启时在准星下方显示手持方块数量，<64 红、<128 黄、其余绿；可切换只统计快捷栏 |
| `Panic - Hydrogen` | Hydrogen | 一键关闭所有其他模块并关闭当前界面，聊天栏提示关闭数量 |

实现说明：
- ScaffoldCounter 没有读取 Scaffold 私有选块字段，改为按当前手持方块类型统计，避免版本内字段变动导致失效。
- Panic 保留自身开启状态，关闭后仍可手动恢复配置，不要求像 Hydrogen 一样重启客户端。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 850 / 850，0 重复、0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 30 秒到主菜单，0 SIGILL、0 Java 异常 |
| 安装包 | `AxtroxxClient-B5.4.jar`，md5 校验与 build jar 一致，jar 内 `VERSION=B5.4` |

## B5.3 — MoonLight / LeaderClient 四模块移植

### 新模块（4 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `LightningTracker - LeaderClient` | LeaderClient | 收到雷击全局实体包时，按 /32 还原坐标并算出八方向与距离，打到聊天栏；新增 8–512 格范围限制防雷暴刷屏 |
| `ItemAlerts - MoonLight` | MoonLight | 10 tick 节流扫描附近玩家，首次发现铁/金/钻石剑、镐、盔甲或隐身时提示；钻石材质按 1.8.9 内部名 EMERALD 正确转换 |
| `Stuck - LeaderClient` | LeaderClient | 原地定身：清零速度与移动输入，拦截除位置包外的发送包；额外放行 KeepAlive，避免定身超时被踢 |
| `NoWeb - MoonLight` | MoonLight | 每 tick 在移动前后把 `isInWeb` 按回 false，免疫蜘蛛网减速 |

实现说明：
- `C00PacketKeepAlive` 在该 jar 里被裁掉，Stuck 只能用类名判断放行。
- ItemAlerts 原版用十几个独立集合，这里收敛为“玩家 → 已提示标记”，并加距离限制与 10 tick 节流。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 847 / 847，0 重复、0 重复 import |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 30 秒到主菜单，0 SIGILL、0 Java 异常 |
| 安装包 | `AxtroxxClient-B5.3.jar`，md5 校验与 build jar 一致，jar 内 `VERSION=B5.3` |

## B5.2 — Hydrogen / LeaderClient 五模块移植

### 新模块（5 个）

| 模块 | 来源 | 说明 |
|---|---|---|
| `AutoBow - Hydrogen` | Hydrogen | 弓满蓄力（≥20 tick）自动松手并补发 RELEASE_USE_ITEM |
| `FastBow - Hydrogen` | Hydrogen | 按住右键瞬间补发 20 个 C04 位置包拉满弓，包数可调 1–40 |
| `AutoType - Hydrogen` | Hydrogen | 开启后发送预设文本/命令并自动关闭；可选低血量触发，只在跌破阈值时发一次 |
| `AutoL - LeaderClient` | LeaderClient | 记录攻击过的玩家，对方死亡时自动公屏念诗 / 发 L / 自定义文本，可带名字 |
| `KillSound - LeaderClient` | LeaderClient | 最后攻击目标死亡时播放 Orb / Pling / Anvil 提示音 |

行为修正与取舍：
- AutoType 原版低血量模式每 tick 都发聊天，等于刷屏；改为跌破阈值只发一次，回到安全血量后重置。
- KillSound 原版依赖自带音频文件，这里改用原版音效，去掉资源依赖。
- AutoL 只保留 Poem / Clear / Custom 三档，未搬运 LeaderClient 的全部梗文本。

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 843 / 843，0 重复 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 30 秒到主菜单，0 SIGILL、0 Java 异常 |
| 安装包 | `AxtroxxClient-B5.2.jar`，md5 校验与 build jar 一致，jar 内 `VERSION=B5.2` |

## B5.1 — Exhibition 三模块移植 + 版本规则固化

### 版本规则（新）

小版本号到 10 进位大版本：**B5.9 → B6.0**。大更新直接跨整数位，小更新/修 bug 只动小数位。规则已写进 `Client.VERSION` 上方注释，后续发布按此执行。

### 新模块（3 个）

| 模块 | 说明 |
|---|---|
| `NoRotate - Exhibition` | 拦截 S08 传送的强制转向。Edit 模式用当前视角回包并在下一个 C06 写回服务端角度，Cancel 模式只回包不补发 |
| `Teams - Exhibition` | 队伍识别。Scoreboard 模式按计分板队伍名匹配，Color 模式按名字颜色匹配；提供 `isSameTeam(Entity)` 静态接口，供光环/ESP 后续接入 |
| `Health - Exhibition` | 快捷栏上方的数值血量（含伤害吸收），颜色随血量红→黄→绿；只保留数值，不重绘原版爱心，避免与 HUD 模块冲突 |

### 审计与回归

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 838 / 838 |
| 重复注册 / 重复 import | 0 / 0 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 30 秒到主菜单，0 SIGILL、0 Java 异常 |
| 安装包 | `AxtroxxClient-B5.1.jar`，md5 `9b4af8eaf0d77ef9ee027d7dafb359bc`，jar 内 `VERSION=B5.1` |

## B5.0 — 大版本收口（B4.33–B4.50 累计实质性更新）

按版本规则：B4.x 一路累积的都是实质功能（Raven/Exhibition/NightX 移植模块、Nova Vision 渲染优化、性能热点整治），不是修 bug，因此整数位进到 **B5.0**。之后纯修复继续走 B5.1、B5.2。

### 本轮内容

| 项目 | 说明 |
|---|---|
| 版本号 | `Client.VERSION` 由 B4.49 同步为 **B5.0**（上一轮检查发现代码版本落后于安装包，本次一并归位） |
| 安装包 | `AxtroxxClient-B5.0.jar`，版本 json / `install.command` / `安装说明.md` 同步改名，旧 B4.50 jar 已移除 |
| 编译 | `./gradlew clientJar --offline` 通过 |
| 启动回归 | 30 秒启动到主菜单，0 SIGILL、0 Java 异常，日志正常进入 `Stopping server` |
| 校验 | build jar 与安装包 md5 一致：`194412b620f1fe0ae465340a6c7a492a`，jar 内 `VERSION=B5.0` |

### B5.0 包含的主要能力

- **模块 835 个**（0 重复注册、0 别名冲突）：Raven / Exhibition / NightX / Augustus 等客户端的可移植模块全部落地，命名 `模块名 - 客户端`。
- **Nova Vision 渲染线**：目标圈、Bed/Chest/Storage/Ore ESP 共享缓存与节流、雷达、ChinaHat、粒子/轨迹/TNT 计时等。
- **性能**：OreESP 500ms 节流、BedESP 静态共享缓存、VisionHud 降频缓存、EventBus 并发安全、Performance 模块动态渲染距离。
- **稳定性**：AutoGapple/AutoRespawn/Spider/VClip 等逻辑修正，配置加载兼容（改名不炸配置）。

## B4.50 — 配置兼容验证 + 两处修正

### 配置加载兼容性验证

确认 `ConfigFile` 的加载逻辑：按 `aliases()[0]` 匹配，找不到会尝试本地化名，仍未匹配的旧键直接忽略。因此 Spider 改名 `Spider - NightX` 不会导致旧配置加载失败，只会丢掉那一个模块的启用状态。

### Performance：动态距离上限失效

Dynamic Distance 开启时，把 Render Distance 从 10 调到 4，动态值可能还停在 8。现在 `apply()` 同时受配置值和 2–12 双重约束。

### ChinaHat：每帧颜色分配

彩虹色从“每个玩家每帧算一次”改成“每帧只算一次、所有玩家共用”，全玩家模式下减少 Color 分配。

### 全量审计

| 检查项 | 结果 |
|---|---|
| 注册总数 / 唯一数 | 835 / 835 |
| 重复注册 | 0 |
| 已注册别名冲突 | 0 |
| NumberValue 越界/步长异常 | 0 |
| 重复 import | 0 |

### 回归

- 编译通过；启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.49 — ChinaHat + 动态渲染距离 + 重复注册修复

### 重复注册修复（真实 Bug）

全量扫描发现 `RadarRaven` 和 `AntiDebuffRaven` 各被注册了两次（这两个类在早前轮次已存在，本轮又注册了一遍）。重复注册会产生两个模块实例，GUI 出现重名项、逻辑跑两遍。

修复后：835 个注册、835 个唯一、0 重复。以后每次审计会同时检查“注册总数 == 唯一类数”。

### ChinaHat - Exhibition（Render，新增）

头顶彩色圆锥帽：

- 纯 GL 几何，不依赖材质；颜色随时间彩虹变化；
- 可只画 KillAura 当前目标；
- 第一人称下不画自己。

### Performance：Dynamic Distance

新增可选开关（默认关）：

- FPS < 30 时每 5 秒降 1 格渲染距离；
- FPS > 55 时每 5 秒升 1 格，最高回到配置值；
- 关闭模块仍还原开启前的原距离。

### 回归

- 编译通过；835 唯一模块、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.48 — ViewPackets + 两处修正

### ViewPackets - Raven（Player，新增）

把收/发包类名打到聊天栏，排查模块发包问题用。Sent / Received 分开开关，每秒最多 20 条，防止 C03 刷屏。

### StorageESP：换世界残留

原来换世界后最多 19 tick 内仍按旧坐标画方框，可能在新世界同坐标出现幽灵箱子。现在检测到世界变化立即清空并重置扫描计数。

### AutoGapple：Head 模式被吸收误伤

B4.44 的“有吸收就跳过”对所有模式生效，但头颅不提供伤害吸收，正确行为是 Head 模式照常吃。现在吸收判断只对金苹果模式生效。

### 回归

- 编译通过；836 模块（+1）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.47 — RodAimbot + JumpReset

### RodAimbot - Raven（Combat）

手持鱼竿右键时自动转向最近敌人并甩竿。

- FOV 30–360（360 = 不限角度）、预测 0–20 tick、距离 3–30；
- 按目标最近两 tick 的位移做线性预测；
- 旋转走 `RotationComponent` 静默发送，下一 tick 才发甩竿包，保证服务端收到的是新朝向；
- 已有钩子在场时不重复甩。

这个 jar 没有 `ItemFishingRod` 类，改用 `Items.fishing_rod` 判断。

### JumpReset - Raven（Combat）

受击那一 tick 自动点空格重置击退。

- Chance 0–100、Require Mouse Down / Moving Forward / Aim 三个条件；
- 高处落地后的第一下受击不触发；
- 跳跃提升/中毒/凋零时不触发；
- 只松开自己按下的跳跃，玩家自己按着不受影响。

### 回归

- 编译通过；835 模块（+2）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.46 — Raven 四连发

### InstantStop - Raven（Movement）

松开全部移动键的那一 tick 清零水平速度，避免惯性多滑一格。Only On Ground / Disable When Flying 两个开关。

### StopMotion - Raven（Movement）

开启时按勾选的 X/Y/Z 轴把速度清零，然后自动关闭。

### NullMove - Raven（Movement）

同时按 W+S 或 A+D 时沿用最后一次单键方向，不再原地卡住。

### AntiDebuff - Raven（Player）

客户端移除失明/反胃，可选移除中毒/凋零/缓慢/挖掘疲劳/虚弱。只是本地移除，服务端仍保留效果；减速类默认关闭，避免客户端移动过快被拉回。

### 回归

- 编译通过；833 模块（+4）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.45 — Dolphin + 两处过滤修复

### Dolphin - Raven（Movement，新增）

水中移动优化：

- 水平速度倍率 1.0–8.0；
- 空格上浮、潜行下潜（下潜时临时关掉潜行输入，避免被原版再削一次速度）；
- Buoyant 悬停；Disable While Using / Disable Vertical While Moving / Forward Only 三个开关；
- 飞行状态自动让位，不抢创造飞行。

### Radar：过滤死亡玩家

尸体还在实体列表里的那一小段时间不再画红点。

### HiderESP：过滤已死亡实体

下落方块被移除但实体还没消失的那一帧不再画方框。

### 回归

- 编译通过；829 模块（+1）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.44 — 批量查修 + Spin

### AutoGapple：Once 模式被伤害吸收吞掉

原来“有吸收时不浪费苹果”的判断写在 `eat()` 里并直接返回 true，导致 Once 模式以为已经吃过，`eatenOnce` 被置位，之后再也不会尝试。

修复：吸收判断提前到 PreUpdate，所有模式一律跳过本次，不消耗 Once 标记；`eat()` 只负责真正进食。

### Performance：渲染距离无法调高

原来目标距离取 `min(开启时的原距离, 配置值)`，用户想把距离从 8 调到 12 永远无效。

修复：直接使用配置值（2–12），关闭时仍还原开启前的原值。

### AutoRespawn：残留死亡界面会反复发包

Instant 模式只要有 `GuiGameOver` 就发复活包，即使玩家已经复活（血量 > 0 且未 dead），500ms 一发。

修复：Instant 只认 `health <= 0 || isDead`。

### Spin - Raven（Player，新增）

开启后按 Speed（1–60 度/tick）旋转 Rotation（30–360 度），转完自动关闭。纯娱乐模块，移动方向会跟着视角走。

### 回归

- 编译通过；828 模块（+1）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.43 — 查 bug 专场

### 1. Spider 别名冲突（真实冲突）

`WallClimb` 的别名里已经包含 `Spider`，B4.29 移植的 NightX Spider 又用了同名别名，两者都注册在案。

修复：NightX 版改名 `Spider - NightX`，符合“模块名 - 客户端”的命名规则。修复后**已注册模块别名冲突 = 0**。

### 2. EventBus 并发读写

`listenerCache` / `callSiteMap` 原来是普通 `HashMap`：模块开关在主线程改，`PacketReceive/PacketSend` 在 Netty 线程派发。切服/进出世界时并发读写可能读到半成品数据。

修复：两者改 `ConcurrentHashMap`。

### 3. EventBus 单监听器异常兜底

内层 catch 从 `Exception` 扩到 `Throwable`，避免 `NoSuchMethodError` / `LinkageError` 这类错误直接打断整条事件链；仍然同一事件只打印一次。

### 其它扫描结论

| 检查项 | 结果 |
|---|---|
| NumberValue 默认值越界 | 0 |
| ModeValue 默认值缺失/不存在 | 0（FlightBase 是构造器动态填充，误报） |
| 已注册模块别名冲突 | 修复后 0 |
| `getEntityByID` 空指针风险 | 仅未注册的 Mimic 存在，不影响运行 |
| getFirst() 越界 | 均有空集合保护 |

### 回归

- 编译通过；827 模块不变；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.42 — Performance 空开关修复

排查发现：这个 jar 的 OptiFine 类全部被混淆成 `net.optifine.a/aa/ab...`，`GameSettings` 里也没有 `ofFastRender` 等字段。B4.40 写的反射保存/还原等于空转，**OptiFine Boost 开关从来没有生效过**。

处理：

- 移除无用的 `OptiFine Boost` 及其反射代码；
- 换成真实可用的 `Fast Clouds`：开启时 `gameSettings.clouds = 0`（关闭云层），关闭时还原原值；
- 原有渲染距离 / Fast Graphics / VSync / 粒子 / VBO 逻辑不变。

### 回归

- 编译通过；827 模块不变；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.41 — VisionHud 每帧减负

Vision HUD 是常驻层，之前有三处每帧开销：

| 问题 | 改法 |
|---|---|
| `width()/height()` 每次调用都 `new ScaledResolution`，一帧 4–6 次 | 渲染时缓存 `event.getScaledResolution()` |
| FPS/Ping 字符串每帧拼接 + 查 `NetworkPlayerInfo` | 移到 10 帧一次的 `refreshModules()` 里缓存 |
| 没有 KillAura 目标时每帧全量 `TargetComponent.f(6.0)` | 改为每 5 帧扫一次，缓存目标并做死亡/换世界校验 |

视觉表现不变，只是把每帧的临时对象和高频查询挪走。

### 回归

- 编译通过；827 模块不变；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.40 — Performance 还原修复 + FakeChat

### Performance：OptiFine 设置还原修复

原来关闭模块时把 `ofFastRender/ofSmoothFps/ofSmoothWorld/ofChunkUpdates/ofTrees/ofDroppedItems` 写死成默认值，用户自己调过的 OptiFine 设置会被覆盖。

现在开启时用反射保存这 6 个字段的原值，关闭时按原值还原；字段不存在（无 OptiFine）时整体跳过。

### FakeChat - Raven（Player）

启用时把配置文本作为本地聊天发给自己，不经过服务器。

- 支持 `&` 颜色码；
- 用字面量 `\n` 分行；
- 发完自动关闭。

### 回归

- 编译通过；827 模块（+1）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.39 — Radar

### Radar - Raven（Render）

HUD 圆形雷达，显示范围内其他玩家的相对位置。

| 项 | 说明 |
|---|---|
| Position | 拖拽定位 |
| Range | 16–128，默认 64 |
| Size | 60–160，默认 90 |
| Rotate | 开=面朝方向朝上，关=固定北朝上 |

- 好友绿点、敌人红点、自己白点；
- 机器人走 `BotManager` 过滤，和 Tracers 一致；
- 雷达底图用 `roundedRectangle` 一次画完，圆点用 3×3 矩形，单帧无额外分配（颜色全为静态常量）。

这个 jar 里 `rotationYaw` 被混淆成 `pl`，已按项目内既有写法处理。

### 回归

- 编译通过；826 模块（+1）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.38 — OreESP 扫描优化 + DamageTint

### OreESP 性能修复（重点）

原版每个 tick 全量扫 (2×42+1)³ ≈ 61 万个方块，一秒 1200 万次 `getBlockState`，是 30 FPS 的主要元凶之一。

三处改动：

| 项 | 改动 |
|---|---|
| 扫描频率 | 每 tick → 每 500ms |
| 默认距离 | 42 → 32（范围仍 16–64） |
| 空气跳过 | 先判 `Blocks.air` 再走矿石判断 |

另外：

- `orePositions` 从 `CopyOnWriteArrayList` 换成 `ArrayList`，去掉每次 add 的整表复制（复杂度从 O(n²) 降到 O(n)）；
- 7 种矿石颜色改为按透明度缓存，不再每帧每个矿石 new Color。

### DamageTint - Raven（Render）

受击时全屏红色叠加，强度随 `hurtTime` 线性衰减，Strength 10–255 默认 80。GUI 打开时不绘制。

### 回归

- 编译通过；825 模块（+1）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.37 — ChestESP 裁剪 + LatencyAlerts

### ChestESP 每帧渲染裁剪

原版 Rise 的 ChestESP 每帧把**所有已加载箱子**丢给 TileEntityRenderer，大型基地一次几百个直接掉帧。

现在：

- 新增 Range 16–128，默认 48；
- 单帧最多渲染 128 个，超出直接跳；
- 保留原 CME 兜底。

### LatencyAlerts - Raven（Player）

每秒采样一次自己的延迟，超过阈值（默认 200ms）聊天提示，冷却默认 3 秒。

### 回归

- 编译通过；824 模块（+1）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.36 — 静态审计 + BreakProgress

### 全量静态审计

扫描全部 `module/impl`：

| 检查项 | 结果 |
|---|---|
| NumberValue 默认值越界 | 0 |
| ModeValue 默认值不存在 | 1 处（TickBase 只有 Post 却写 Legit）→ 已修 |
| @ModuleInfo 类未注册 | 8 个：6 个是有意的旧版重复（Old/Legacy 系），Mimic / ProximityVoiceChat / Data / NoPitchLimit 为半成品或纯数据采集，保持不注册 |

TickBase 的 `setDefault("Legit")` 实际会回退到第一个模式，GUI 显示没问题，但代码语义是错的，已改成 Post。

### BreakProgress - Raven（Render）

准星下方 60×4 进度条，左→右填充，颜色随进度绿→红。

- 进度取 `playerController.curBlockDamageMP`，和真实挖掘同步；
- 松手 250ms 后自动隐藏，不卡住；
- GUI 打开时不绘制。

### 回归

- 编译通过；823 模块（+1）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.35 — Raven 视觉三件套

### FlameTrail - Raven（Render）

移动时在身后每 tick 补 2 枚火焰粒子；站立不动不刷，纯客户端不再发包。

### HitParticles - Raven（Render）

命中时在目标身体中心撒 10 枚粒子，Mode 可选 Crit / Flame / Heart / Smoke。

### TNTTimer - Raven（Render）

高亮 32 格内被点燃的 TNT，方框颜色随引信线性变化：刚点燃纯绿 → 爆炸纯红。默认引信 80 tick。

三件套都是 Render 类，不新增发包路径。

### 回归

- 编译通过；822 模块（+3）、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.34 — 渲染热点优化

不新增模块，针对帧率做三处真实减负。

### BedESP 共享扫描缓存（8 个变体）

原来每个开启的 BedESP 变体都独立扫 65³ ≈ 27 万方块，开两个就翻倍。

现在静态缓存一份 32 格结果，100 tick 内复用；玩家移动超过 16 格、世界变化、时间跳变才重扫。各变体仍按自己的 Range 过滤（16–64，超过 32 按 32 截断）。

缓存用 `WeakReference` 持世界引用，切服后不会把旧世界钉在内存里。

### TargetESP 圆环改单批绘制

原来每圈 12 段 × 2 圈 = 24 次 `drawLine`，每次都要切纹理/混合/矩阵。

改成两次 `GL_LINE_LOOP`，每目标只一次 push/pop，颜色也改成常量，不再每帧 new Color。

### DrinkingAlert 去掉每 tick 分配

`stillDrinking` 改为复用字段，每 tick 只 clear 不再 new HashSet。

### 回归

- 编译通过；819 模块不变；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.33 — 查修专场

本轮不新增模块，只修上一批遗留问题。

### ChestAura 大箱子重试死锁（影响 8 个变体）

B4.29 加了 2 秒超时重试，但只释放被点击的那一半坐标。大箱子另一半仍在 `opened` 里，下一轮 `expandOpenedChests` 会把它重新加回来，结果永远不重试。

修复：超时释放时同时移除相邻的同类箱子方块（大箱子最多两半），再置 `expandedCount = -1` 强制重扫。

### VClip 破坏正常潜行

Augustus 原版用潜行键每 tick 触发，开启模块后正常潜行会一路下坠。改为**开启模块时传送一次**，建议绑键使用；飞行状态仍然不触发。

### Plugins 在主菜单开启会直接超时

原来在 `onEnable` 就发 C14 并开始计时，主菜单没有网络连接，进服后第一 tick 就判超时。改为进世界后第一次 PreUpdate 才发请求并开始计时。

### 回归

- 编译通过；819 模块、0 重复注册；
- 启动 30 秒无 SIGILL、无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.32 — VClip / MidPearl / MidClick / StorageESP

本轮开始从 Augustus 与 Exhibition 取货。

### VClip（移植自 Augustus，Movement）

潜行键边沿触发，垂直穿 1–10 格（默认 3），Down/Up 可选。

Augustus 原版按住每 tick 掉 3 格，这里改为一次按下只跳一段，并补发 `C04` 位置包。飞行状态不触发。

### MidPearl（移植自 Exhibition，Player）

中键按下锁定热键栏珍珠槽，松开投掷；`Spoof` 默认开，投完还原原槽位。松手前会重新校验珍珠是否还在。

### MidClick（移植自 Augustus，Player）

中键点玩家切换好友名单，走 `FriendManager` 持久化（`social.txt`），重启后仍生效。

### StorageESP（移植自 Augustus，Render）

容器类方块穿墙透视，20 tick 扫一次，范围 8–64 默认 32，按类型配色：

| 方块 | 颜色 |
|---|---|
| 箱子 | 金 |
| 末影箱 | 紫 |
| 熔炉 | 灰 |
| 漏斗 | 深灰 |
| 发射器/投掷器 | 棕 |
| 酿造台 | 粉紫 |

### 回归

- 编译通过；819 模块、0 重复注册；
- 启动 30 秒无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.31 — TargetESP + QuickExploits 移植

### TargetESP（移植自 NightX，Render）

记录被攻击过的实体，在脚下画黑 + 紫双色圆环（12 段）。

- 范围值 3–12，默认 6，超出范围、目标死亡、换世界都会自动移除；
- 绘制沿用本客户端的 `RenderUtil.drawLine`，自动处理相机偏移，不用手写 renderManager 坐标；
- 命中机器人过滤走 `BotManager`，和 Tracers 保持一致。

### QuickExploits（移植自 NightX，Exploit）

只搬了不依赖混淆字段的两项：

| 项 | 说明 |
|---|---|
| Regen | 饱食度 >18 且血量 <18 时按倍率补 C03，旧服回血用 |
| Fire Reducer | 着火时补 C03 加速灭火 |

NightX 原版的 PerfectHorseJump / FastBow 依赖骑乘与弓的混淆字段，这里不搬，避免换版本直接崩。两项均默认关闭。

### 查修

- 首轮启动回归出现一次 `SIGILL / AppKit _crashOnException`，在 LWJGL 初始化前，与本轮模块无关；重跑通过，判断为快速重启窗口的偶发 AppKit 断言。崩溃日志已移除。
- 模块数 813 → 815，0 重复注册。

### 回归

- 编译通过，启动 30 秒无 Java 异常（仅环境相关的音频/贴图警告）。

## B4.30 — Plugins / DrinkingAlert / HiderESP 移植

### Plugins（移植自 NightX，Exploit）

启用时发一次 `C14PacketTabComplete("/")`，收到 `S3APacketTabComplete` 后按 `插件名:命令` 解析去重，按字母序输出。

- 返回包在 Netty 线程 → 只暂存字符串，输出放到主线程 PreUpdate；
- 2 秒无回包自动提示超时并关闭模块，不会一直挂着；
- 服务端关闭 Tab 补全时提示 none found。

### DrinkingAlert（移植自 NightX，Player）

周围玩家开始喝药水时聊天提示。按玩家名记录状态，只在“开始喝”的那一 tick 提示一次；喝完或离开视野后自动移除，下次再喝重新提示。

### HiderESP（移植自 NightX，Render）

高亮 32 格内的下落方块（沙子/沙砾/铁砧），穿墙渲染、可调范围 8–64。

NightX 原版还会追踪被替换的方块坐标，数据源在它的 mixin 里，本客户端没有对应钩子，只保留实体高亮。

### 回归

- 编译通过；813 模块、0 重复注册；
- 启动 30 秒无 Java 异常（仅环境相关的音频/贴图/shader 警告）。

## B4.29 — AutoRespawn + ChestAura 打开失败重试

### AutoRespawn（移植自 NightX，Player）

死亡后自动复活并关闭死亡界面。

| 项 | 说明 |
|---|---|
| Instant | 默认开，血量归零/死亡立即复活 |
| Delay | 0–2000ms，默认 300，仅 Instant 关闭时可见 |

这个 jar 的 `GuiGameOver` 没有 `enableButtonsTimer`，改用“界面打开时长”判断，并加 500ms 最小重试间隔防止刷包。

### ChestAura 全系（Zen/Vape/Expo/Raven/Myau/Onyx/LiquidBounce/Loftily）

之前坐标一旦交互失败会永久标记，箱子永远不再点。现在：

- 发出 `C08` 后把坐标放进 pending 队列；
- 收到 `S2DPacketOpenWindow` 即确认成功并清空队列；
- 2 秒内没确认则从已开集合里放开该坐标，下一轮自动重试；
- 别人正在用的箱子（`numPlayersUsing > 0`）只标脏、不进重试队列，避免撞锁。

网络线程只写一个 `volatile` 标记，pending 扫描全部在主线程，避免并发遍历问题。

### Spider（移植自 NightX，Movement）

贴墙爬升，保留三种不依赖方块碰撞箱改写的模式：

- Simple：贴墙每 tick `motionY = 0.2`；
- Jump：每 8 tick `motionY = 0.42`；
- AAC Glide：贴墙 `motionY = -0.189`，蜘蛛网内不接管。

梯子、水里、岩浆里全部交给原版，避免和 MoveUtil 打架。

### Tweaks（移植自 NightX，Player）

按住潜行键时按周期松开/按下，减少潜行减速。只在物理潜行键真的按住时接管，模块本身不会强制玩家潜行。

### BrandSpoofer（移植自 NightX，Exploit）

拦截 `MC|Brand`，替换成 Vanilla / OptiFine / Fabric / Lunar / LabyMod / CheatBreaker / PvPLounge / Geyser / Custom 的品牌标识。单人内置服务器不处理。

### 回归

- 编译通过；810 模块、0 重复注册；
- 启动 30 秒无 Java 异常（仅环境相关的音频/贴图/shader 警告）。

## B4.28 — AutoGapple + AntiFrozen 移植

### AutoGapple（移植自 NightX）

血量低于阈值时静默吃金苹果。

| 项 | 说明 |
|---|---|
| Mode | Auto / Once / Head |
| Health | 1–20，默认 10 |
| Delay | 0–1000ms，默认 150 |
| No Absorption | 有伤害吸收时不浪费苹果（默认开） |

进食流程：静默切槽 → `C08` 使用 → 补 35 个 `C03` 跳满进食时间 → 切回原槽。全程不改本地手持显示。

### AntiFrozen（移植自 NightX）

拦截标题包含关键词的容器界面（默认 `frozen`），关键词可用逗号配置。

### 查修

- 此 jar 里 `C09PacketHeldItemChange` 被混淆成 `net.minecraft.network.play.client.l`，改用客户端 `SlotComponent.setSlot` 走同一条发包链路，避免直接依赖混淆类名；
- Once 模式没苹果时改为**静默重试**，且提示只打一次，不会每 150ms 刷屏；
- Head 模式同样走静默切槽，不会把主手留在头颅上。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**806 注册模块 / 806 唯一 / 0 别名冲突**。
- 启动 30 秒：`[Event]` 报错 0、Java 异常 0。
- 注入包更新到 **B4.28** 并重新安装，B4.27 目录已清理。

### 已知风险

- 35 个 `C03` 跳过进食属于经典方案，部分现代反作弊会直接判定异常；
- Head 模式依赖服务端插件支持头颅回血，纯原版服务器吃了没用。

## B4.27 — BowAura + SilentSneak 移植

### BowAura（移植自 NightX）

拉弓时自动把准星压到最近的敌人身上。

| 项 | 说明 |
|---|---|
| Range | 3–80，默认 30 |
| Speed | 转向速度，默认 10 |
| Through Walls | 默认关，开启后不算视线遮挡 |
| Teams / Bot Check | 同队与机器人不选 |

- 用箭矢弹道解仰角：初速 3.0、重力 0.05，`v² − sqrt(v⁴ − g(g·d² + 2h·v²))`，无解时退化为直瞄；
- 只做瞄准，不自动放箭（与原版一致）。

### SilentSneak（移植自 NightX）

| 模式 | 行为 |
|---|---|
| Normal | 只给服务端发 `START_SNEAKING`，本地不减速 |
| Legit | 直接按住潜行键 |

- Normal 模式在玩家自己潜行时交给原版发包，不重复发；
- 关闭模块时补发 `STOP_SNEAKING`，不会让服务端一直认为你在潜行。

### 查修

- SilentSneak 的 Normal 模式用 `PreMotionEvent` 发包，保证在移动包之前到达服务端；
- 两个模块的发包都走 `PacketUtil.sendNoEvent`，避免被其他发包监听改写。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**804 注册模块 / 804 唯一 / 0 别名冲突**。
- 启动 30 秒：`[Event]` 报错 0、Java 异常 0。
- 注入包更新到 **B4.27** 并重新安装，B4.26 目录已清理。

### 已知差异

- BowAura 按满蓄力计算弹道，蓄力不足时会偏高；
- SilentSneak 的 Normal 模式会让服务端按潜行判定体积/速度，可能产生轻微位置回拉。

## B4.26 — 三个 NightX 移动模块移植

### AutoParkour

移动中站在方块边缘时自动起跳。

- 潜行、按住跳跃键时不接管；
- 用 `getCollidingBoundingBoxes` 判断脚下 0.5 格是否悬空，比按距离猜边缘更准。

### FastLadder

梯子上按自定义速度上下移动。

- `Up Speed` / `Down Speed` 可调（默认 0.3 / 0.15）；
- 走 `MoveEvent` 接管纵向位移并清零 `motionY`，避免和原版重力叠加；
- 原版的多套 AAC/Spartan 硬编码预设没有搬 —— 只保留可调数值，避免写死反作弊阈值。

### VehicleJump

上船后延迟发送“下船”输入，离船瞬间给横向/纵向加速。

| 项 | 说明 |
|---|---|
| Boost | 直接覆盖动量（默认 H2 / V2） |
| Launch | 叠加动量，附近没有船就停止 |
| Auto Destroy | 离船后自动攻击附近船（默认关） |

### 查修

- 此 jar 里 `isRiding` 是方法不是字段，按方法调用；
- 所有发包走 `PacketUtil.sendNoEvent`，不会被其他模块的发包监听二次改写。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**802 注册模块 / 802 唯一 / 0 别名冲突**。
- 启动 30 秒：`[Event]` 报错 0、Java 异常 0。
- 注入包更新到 **B4.26** 并重新安装，B4.25 目录已清理。

### 已知差异

- FastLadder 只保留数值模式，没有 AAC3.0.5/Clip 这些需要方块碰撞箱 hook 的模式；
- VehicleJump 的相机方向用 `cameraYaw`，与原版一致，但第三人称下弹射方向可能偏移。

## B4.25 — TriggerBot 移植（NightX）+ AutoAnduril 抢槽修复

### TriggerBot（移植自 NightX）

准星压在目标身上时按设定 CPS 自动攻击。

| 项 | 说明 |
|---|---|
| Min / Max CPS | 1–20，默认 10–12，每次攻击后重新随机冷却 |
| Only Weapon | 只持剑时触发 |
| Teams / Bot Check | 同队、已标记机器人不触发；好友永远排除 |
| 安全 | 吃东西/拉弓时不攻击；开界面不触发 |

与 NightX 原版的差异：原版挂在 Render3D（受帧率影响），这里改到 PreUpdate 按 tick 计时，20 CPS 上限下更稳定。

### AutoAnduril 抢槽修复

原逻辑在 hold 期间如果玩家手动换槽，hold 结束时仍会强行切回 `previousSlot`，把人手动选的槽位抢走。
现在记录 `activeSlot`（自己切到的 Anduril 槽），玩家一动快捷栏就直接放弃接管，不再强行还原。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**799 注册模块 / 799 唯一 / 0 别名冲突**。
- 启动 30 秒：`[Event]` 报错 0、Java 异常 0。
- 注入包更新到 **B4.25** 并重新安装，B4.24 目录已清理。

## B4.24 — AutoAnduril 移植 + NickHider 拓展到 Tab

### AutoAnduril（移植自 Myau）

定时把主手切到名字带 `Anduril` 的剑，保持 N tick 后切回，用来触发自动格挡。

| 项 | 说明 |
|---|---|
| Interval | 0–100 tick，默认 40 |
| Hold | 0–20 tick，默认 1 |
| Speed Check | 有速度药水时不切（避免打断走位） |

- 挖方块（准星对方块且按住攻击键）、手持方块按住右键、非剑使用物品时都不抢主手；
- 开任何界面直接跳过（不依赖 InvWalk）；
- 关闭模块或提前手动换槽会把主手还原，不会把你卡在 Anduril 上；
- 切槽走真实 `currentItem` + `syncCurrentPlayItem()`，不是静默切槽。

### NickHider 拓展

- 除了聊天栏，现在也把 **Tab 列表里自己那一行**替换成别名；
- 玩家列表刷新（重连/新玩家加入）后会自动重写，不会掉回真名；
- 关闭模块时把 displayName 置空，恢复真实名字。

### 查修

- 此 jar 里 `keyBindAttack` / `keyBindUseItem` 被混淆成 `cgK` / `cgI`，已按实际字段名取；
- `switchTo` 补 `playerController` 空判断，避免在主菜单关闭模块时 NPE。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**798 注册模块 / 798 唯一 / 0 别名冲突**。
- 启动 30 秒：`[Event]` 报错 0、Java 异常 0。
- 注入包更新到 **B4.24** 并重新安装，B4.23 目录已清理。

### 已知差异

- Myau 的 AutoAnduril 会与 InvWalk 联动（开背包也能切），这里直接跳过界面；
- 只认物品显示名包含 `anduril` 的剑，其他自定义服务器命名需自行改词。

## B4.23 — 查 bug（BedTracker 漏报 / KnockbackDelay 多余延迟 / LagRange 尾部丢包）

### 修复

| 问题 | 影响 | 修复 |
|---|---|---|
| BedTracker 只监听单格 `S23/S24` | 服务端用 `S22PacketMultiBlockChange` 批量拆床时会漏报 | 增加 S22 分支，遍历本次变更格判断是否靠近床 |
| `bedPos` 非 volatile | Netty 线程读床坐标做过滤，可能读到旧值 | 改为 `volatile` |
| KnockbackDelay 在延迟为 0 时仍扣包 | 地面延迟设 0 也会晚一个 tick（最多 50ms） | 收到包时先看当前状态的有效延迟，≤0 直接放行 |
| LagRange 释放后通道仍扣着尾部包 | 目标离开瞬间的几十毫秒包可能滞留到空闲回收 | `release()` 后连续 3 tick 继续 `dispatch()`，确保清干净 |

### 复查结论

- 事件总线逐监听器捕获后，启动 30 秒 `[Event]` 报错 0 条，说明现有监听器没有隐藏异常；
- 797 个注册模块别名无冲突，`this.e(X.class)` 引用的类全部已注册；
- 新模块的 `NumberValue` 默认值全部落在 min–max 内。

### 回归

- 编译：BUILD SUCCESSFUL。
- 启动 30 秒：Java 异常 0 条。
- 注入包更新到 **B4.23** 并重新安装，B4.22 目录已清理。

### 仍存

- 床所在区块未加载时不会立刻判定破坏，等区块重新加载或下次方块变动才复核；
- LagRange 的 blink 通道内部细节仍依赖 Rise 的 `BlinkComponent`，极端情况下可能在关闭后 100ms 内还有少量滞留包（已用 3 tick drain 缓解）。

## B4.22 — BedTracker 床被破坏提醒

### 新增

- 监听 `S24PacketBlockAction` / `S23PacketBlockChange`，坐标落在床（含大床相邻半格）时在主线程复核方块类型；
- 床真的没了 → 清空坐标、聊天提示 `Your bed was destroyed` 并按当前音效设置播放；
- 只是另一半被更新、实际床还在 → 自动把坐标切到存活的那一半，不误报。

### 查修

- 区块未加载时 `getBlockState` 返回空气，会把床误判成被破坏 → 复核前先 `isBlockLoaded`，未加载直接跳过（下次方块变动会重新触发）；
- 坐标判定用曼哈顿距离 1，只覆盖大床两半，不会把相邻的普通方块算进来。

### 回归

- 编译：BUILD SUCCESSFUL。
- 启动 30 秒：`[Event]` 报错 0 条、Java 异常 0 条。
- 注入包更新到 **B4.22** 并重新安装，B4.21 目录已清理。

## B4.21 — 事件总线容错（一个监听器崩掉不再拖垮全部模块）

### 问题

`EventBus.d()` 只在最外层包了一层 `catch (Exception) { return; }`，而且是**整条链**的 try：
任何监听器抛一次异常，后面所有监听器的这一 tick 全部被跳过，且异常被静默吞掉，控制台完全看不到。

### 修复

- 每个监听器单独 try/catch，单个模块出错只影响它自己；
- 首次出错打印事件类型 + 堆栈，同一事件类型只打印一次，避免每 tick 刷屏。

### 回归

- 编译：BUILD SUCCESSFUL。
- 启动 35 秒：`[Event]` 报错 0 条、Java 异常 0 条（只有既有的 OptiFine CTM 贴图缺失提示），说明现有模块的监听器没有隐藏异常。
- 注入包更新到 **B4.21** 并重新安装，B4.20 目录已清理。

## B4.20 — BedTracker 关键词配置 + 滑块审计

### 变更

- BedTracker 的开局识别从写死英文改为 `Keywords` 字符串（逗号分隔，默认 `protect your bed,destroy the enemy bed`），中文端直接加自己的开场白即可；
- 关键词比较统一转小写，输入带空格也能匹配。

### 审计

- 扫描全部 `NumberValue` 的默认值是否落在 min–max 内：**0 个越界**（滑块打开即异常的问题不存在）；
- 确认 `ConfigFile` 对 `StringValue` 有独立分支（读取/写入/重置都覆盖），BedTracker 的新配置能正常存盘。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**797 注册模块 / 797 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.20** 并重新安装，B4.19 目录已清理。

### 结论

Myau 侧可移植模块已基本对齐：剩余 `ViewClip`（依赖 mixin，单独搬过来只是重载渲染器）、`AntiObbyTrap`（只是给 mixin 用的判定函数）、`BedNuker`（`BedBreaker` 已覆盖）、`GuiModule/HUD/TabGui`（本客户端有自己的 UI 体系）。

## B4.19 — KnockbackDelay + 两处收尾

### KnockbackDelay（移植自 Myau，简化版）

延迟作用在自己身上的击退包（`S12PacketEntityVelocity` / `S27PacketExplosion`），到点再交给原版处理。

| 项 | 说明 |
|---|---|
| Air Delay / Ground Delay | 空中默认 90ms、地面默认 0ms |
| Chance | 按概率触发 |
| Only Sword | 仅持剑时生效 |
| Require Target | 准星指着实体才生效 |
| 安全 | 队列上限 200，关闭模块/切换世界时全部补发 |

**为什么是简化版**：Myau 会把几乎所有入站包一起扣住，但此 jar 里 `S19`（伤害状态）、`S2F`（窗口槽位）、`S25`（方块破坏动画）都被混淆成单字母类名，无法可靠识别；扣错包会导致伤害动画/背包/破坏进度一起卡住。所以只延迟真正推动玩家的两类包。

### 收尾

- **MoreKB**：`hurtTime == 10` 改为 `hurtTime == maxHurtTime`，不再假设服务端 maxHurtTime 一定是 10；
- **BedTracker**：扫描半径改为可配置（10–40），不再写死 25。

### 查修（写的时候就处理）

- `pendingAdd` 与 `packets` 双队列分离，网络线程只入队，主线程消费，避免跨线程改同一队列；
- 过期实体/世界已切换时 `processPacket` 抛错会被丢掉，不会刷屏；
- `WorldChangeEvent` 强制补发，避免切服后队列里挂着旧世界的击退包。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**797 注册模块 / 797 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.19** 并重新安装，B4.18 目录已清理。

### 已知差异

- 只延迟击退两类包，不像 Myau 那样扣住全部入站包（原因见上）；
- 主线程补发入站包与原版 1.8 的 Netty 处理存在同类线程竞争，与原客户端行为一致。

## B4.18 — AntiObfuscate + BedTracker

### AntiObfuscate（移植自 Myau）

去掉聊天里的 `§k` 乱码：服主用来藏关键词的那套失效。就地改组件文本，不影响点击/悬停事件。

### BedTracker（移植自 Myau）

开局按服务端开场白（`protect your bed` / `destroy the enemy bed`）+ 传送包定位自家床，之后做敌人与末影珍珠预警。

| 项 | 说明 |
|---|---|
| 扫描 | 以玩家为原点 51³，按 tick 分片（8000 方块/tick，约 17 tick 完成），未加载区块直接跳过 |
| 兜底 | 服务器不发传送包时，10 秒后按当前位置直接扫 |
| 预警 | `Alert Range` 内敌人提示距离；`Alert On Pearl` 提示持珍珠的敌人；新出现的珍珠实体也会提示 |
| 过滤 | 好友 / 同队 / 死亡 / 自己扔的珍珠 |
| 音效 | None / Meow / Anvil，找到床固定播 `note.pling` |
| HUD | 可拖动，显示 `Bed 距离m`，32 格内绿、64 格内黄、更远红 |

### 查修

- 扫描若用 `getBlockState` 直接扫 13 万方块会同步加载区块、把主线程卡死 → 先 `isBlockLoaded` 过滤再取方块；
- 找到床的音效原本误走预警音效分支（会变成静音）→ 改成显式 `note.pling`；
- 玩家自己扔的珍珠会触发预警 → 用 `EntityEnderPearl.getThrower()` 排除；
- 换局/回大厅会拿旧床坐标继续预警 → 监听 `WorldChangeEvent` 清空床坐标、冷却与珍珠记录。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**796 注册模块 / 796 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.18** 并重新安装，B4.17 目录已清理。

### 已知差异

- Myau 的宏（靠近床自动执行 `/lobby`）未移植：属于自动指令，风险高，需要你确认再加；
- HUD 位置/缩放比 Myau 简化，只保留拖动位置。

## B4.17 — 查 bug（Stasis 下沉 / GuiClicker 坐标）

针对 B4.13–B4.16 新加模块的复查。

### 修复

- **Stasis 会缓慢下沉**：原来只把 `motionY` 清零，重力每 tick 仍会推动位置，45 tick 累计下沉约 3.5 格，可能陷进方块。
  现在开启时记录坐标，悬停期间在 `PreUpdateEvent` 和 `PostMotionEvent` 各拉回一次坐标，并清零 `fallDistance`；帧间不再有累计位移。
- **GuiClicker 点错槽位**：与 B4.12 修的 `InventoryClicker` 同一个错误 —— 每 tick 读 `Mouse.getEventX/Y`，拿到的是 0 或上一次事件的过期坐标。改为 `Mouse.getX/Y`，并在离开容器界面时重置连击计数。

### 复查结论（无需修改）

| 检查项 | 结果 |
|---|---|
| LagRange 通道回收 | `BlinkChannel.bp()` 会清空 ticket，`bd()` 随之为 false，通道空闲 100ms 后自动失效，不会永久吞包 |
| LagRange 调用栈 key | `blink()` / `dispatch()` 的调用栈首个非 BlinkComponent 类都是 `LagRange`，与其他模块通道隔离 |
| MoreKB | `sprintingTicksLeft` 在 `EntityPlayerSP`，`hurtTime == 10` 与 maxHurtTime 一致，模式分支无空指针 |
| NickHider | 就地改 `ChatComponentText.XS`，递归 sibling；组件为 null、名字为空的路径均已守卫 |
| 包事件空守卫 | B4.12 加过的守卫仍在，未发现回退 |
| GUI 里的 `getEventX` | ClickGUI 的 `mouseClicked` 回调期间事件上下文有效，不属于同类错误 |

### 回归

- 编译：BUILD SUCCESSFUL。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.17** 并重新安装，B4.16 目录已清理。

### 已知冗余

- `GuiClicker` 与 B4.8 移植的 `InventoryClicker` 功能重叠（一个在 GHOST、一个在 PLAYER），暂未合并。

## B4.16 — NickHider 移植

移植 Myau 的 NickHider：在聊天栏把本地玩家名替换成自定义别名。

- `Name`：替换后的显示名，默认 `You`，支持 `§` 颜色码；
- 在 `PacketReceiveEvent` 里直接改聊天组件原文，渲染前就完成替换；
- 递归处理 sibling，服务端把名字拆成多段也能替换干净；
- 就地改 `ChatComponentText` 的文本字段，不重建组件，聊天里的点击/悬停事件不会丢。

### 查修

- 此版本 jar 的聊天包是混淆名 `net.minecraft.network.play.server.c`，聊天文本类 `net.minecraft.util.s` 的字段是 `XS`（已用 `arc()` 的字节码确认它就是文本），所以没有走反射；
- 替换只在模块开启时注册监听器，关闭后零开销；
- 别名与玩家名相同、或别名为空时直接跳过，避免无意义遍历。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**794 注册模块 / 794 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.16** 并重新安装，B4.15 目录已清理。

### 已知差异

- Myau 的 `scoreboard`（把计分板日期打码）与 `level` 两个开关未移植：本客户端计分板走自定义渲染，需要单独接 `ScoreBoard` 模块；
- 只处理聊天栏，Tab 列表与头顶名牌不替换。

## B4.15 — Stasis 移植

移植 Myau 的 Stasis：空中原地悬停，扣住所有位置包（只放行纯视角包），到时间后恢复动量自由落体。

- `Hold Ticks` 10–100（默认 45）；
- 悬停期间每 tick 清零动量，并把 `MoveInputEvent` 的前后左右/跳跃/潜行全部归零；
- 释放后恢复开启时保存的动量，落地 3 tick 后自动关闭；
- 地面上开启 3 tick 后自动关闭（没有悬停意义）；
- 中途关闭会把动量还原，不会卡在半空没有速度。

### 查修

- 只拦截 `C03PacketPlayer` 且排除 `C05PacketPlayerLook`，视角包正常放行，服务端不会判定无响应；
- 包拦截事件在 Netty 线程，只做类型判断与取消，不读世界；
- `setEnabled(false)` 在 PreUpdate 里调用是安全的：事件总线派发用的是监听器快照。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**793 注册模块 / 793 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.15** 并重新安装，B4.14 目录已清理。

### 已知差异

- Myau 还有 `LivingUpdate`/`Strafe` 两处零动量，本客户端没有对应事件，用 PreUpdate + MoveInput 覆盖同等效果；
- 释放瞬间本地与服务器位置可能有少量偏差，属于该玩法的固有代价。

## B4.14 — LagRange 移植

移植 Myau 的 LagRange（Delay Blink 模式）：范围内有敌人时进入 blink，扣住移动/交互包，每 N tick 放行一次，让服务端看到的位置落后于本地。

- `Range` 3–100（默认 10）、`Blink Ticks` 1–10（默认 3）；
- `Weapons Only` + `Allow Tools`：默认只持剑/斧触发，可选放开工具；
- `Bot Check`：走客户端 `BotManager`，已标记的机器人不算目标；
- `Teams`：同队不触发；
- 开界面、挖方块、吃东西/拉弓时自动放行，避免把交互一起卡死。

### 查修

- 卡的通道走 `BlinkComponent`，其 key 由调用栈类名决定，所以通道与客户端的 Blink 模块、各 bypass 模块互不串台；
- 通道空闲 100ms 会被 `BlinkComponent` 自动回收，模块关闭时也会显式 `dispatch()` 补发，不留半截状态；
- 目标用 `playerEntities` 直接遍历 + 最近优先，避免每 tick 全量 `loadedEntityList` 扫描。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**792 注册模块 / 792 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.14** 并重新安装，B4.13 目录已清理。

### 已知差异

- Myau 的 `Lag` 模式依赖它自己的 lagManager，本客户端没有对应组件，未移植；
- 未接入 KillAura 自动格挡联动（Myau 里会临时关闭 blink）。

## B4.13 — MoreKB 移植

移植 Myau 的 MoreKB：命中后重置冲刺状态，让服务端再记一次击退。

| 模式 | 行为 |
|---|---|
| Legit | 本地 `setSprinting(false/true)`，不发额外包 |
| Legit Fast | 命中后下一 tick 把 `sprintingTicksLeft` 清零 |
| Less Packet | 发 1 个 START_SPRINTING |
| Packet | 发 STOP + START |
| Double Packet | 发两轮 STOP + START |

- `Intelligent`：目标背对超过 120° 时不发包，避免击退方向被算歪；
- `Only Ground`：Legit Fast 仅在地面触发；
- 只在服务端确认受伤那一 tick（`hurtTime == 10`）动手，避免本地猜测打出空包。

### 查修

- Myau 的 Legit Fast 命中后若一直不移动，`target` 会永久保留，很久以后突然清零冲刺；这里加了 3 tick 超时丢弃。
- `sprintingTicksLeft` 在 `EntityPlayerSP` 上（不在 `EntityLivingBase`），已按此版本 jar 的字段位置取值。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**791 注册模块 / 791 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.13** 并重新安装，B4.12 目录已清理。

## B4.12 — 深度查 bug（跨线程 / 空指针 / 静默切槽）

本轮不加功能，只修查出来的真实问题。

### 跨线程

`PacketReceiveEvent` / `PacketSendEvent` 由 `NetworkManager` 在 **Netty 线程**派发：
- `ChatUtil` 统一改为主线程出口：非主线程用 `addScheduledTask`，格式化和本地化也放到主线程。此前约 40 个包监听模块会直接在网络线程改 `GuiNewChat` 的列表，和渲染线程抢同一份数据。
- `PacketQueueComponent` 在发包线程调用 `ConfigManager.tn()`（遍历所有模块并写 JSON），改为回主线程执行。
- `ProtocolFixComponent` 先用 `getConnections().isEmpty()` 判断再 `next()`，修复 Via 尚未建连时的 `NoSuchElementException`；C07 分支补 `theWorld` 空检查。

### 空指针

- 常驻组件在包监听里直接解引用玩家：`ParticleDistanceComponent`（S2A）、`ItemDamageComponent`（S12）、`FlyingPacketFixComponent`（发包事件）全部加 `thePlayer` 守卫。
- `UserLookupComponent` 的 Tick 扫描补 `theWorld` 守卫；`MurderMystery`、`LightningTracker` 补世界/玩家守卫。
- `Module.setEnabled` 加兜底：主菜单点 GUI 或读配置时，部分模块 `onEnable` 会直接读 `thePlayer`（扫出 33 个），现在失败只打印堆栈，不再崩客户端。

### 功能错误

- **AutoSwap 实际没生效**：原来用 `SlotComponent.setSlot()`（静默切槽），下一 tick 就被重置，玩家手里永远是耗尽的旧物品，还会每 tick 重复发 C09。改为真正改 `currentItem` + `syncCurrentPlayItem()`。
- **InventoryClicker 点错槽位**：改用 `Mouse.getX/getY`；`getEventX/getEventY` 只有事件轮询那一刻有效，每 tick 调用会拿到 0 或过期坐标。
- **AutoWalk 卡键**：模块开着但把 AutoWalk/AutoJump 开关关掉时，模拟的按下状态没有解除，现在按物理键状态还原。
- `ChestAura` 邻接箱子展开改为仅在坐标集合变化时执行，避免已开箱子越多每 tick 越慢。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**790 注册模块 / 790 解析到源文件 / 0 别名冲突**；所有 `this.e(X.class)` 的 X 均已注册（0 个空指针查找）。
- 启动 30 秒：无 Java 异常（仅既有 OptiFine CTM 贴图缺失提示）。
- 注入包更新到 **B4.12** 并重新安装，B4.11 目录已清理。

### 未覆盖 / 已知

- 包事件里读 `theWorld` 的实体表（如 HitSelect 取攻击目标）仍是跨线程读；异常会被事件总线吞掉，暂未观察到崩溃。
- ChestAura 一次打开失败（服务端拒绝）后仍会把该箱子记为已开，不会重试。

## B4.11 — 好友 / 目标名单持久化

修掉 B4.10 留下的缺陷：`FriendManager` 之前只存内存，重启即清空。

- 新增 `run/Axtroxx/social.txt`，格式 `F:名字` / `T:名字`；
- `j/k/l/m` 每次增删立即落盘，`/friend`、`/target`、MCF、Vappy GUI 好友页删除全部走同一入口，自动生效；
- `Client#init` 在 `fileManager.init()` 之后调用 `FriendManager.load()`，目录保证已创建；
- 读/写都包了异常兜底，文件损坏或目录不可写不影响启动，内存名单照常工作；
- 启动打印 `[Social] Loaded X friends, Y targets`，方便排查。

### 查修

- 写入前清洗换行符，防止名字里的 `\n` 把文件格式写坏；
- 只有文件存在时才读盘，首次启动不会凭空创建空文件；
- `FileManager.DIRECTORY` 是静态初始化，早期访问可能拿不到 Minecraft 实例，`file()` 用 `catch (Throwable)` 兜住并返回 null，避免 `ExceptionInInitializerError` 连锁崩溃。

### 回归

- 编译：BUILD SUCCESSFUL。
- 读盘验证：预置 `F:Alpha / F:Beta / T:Gamma` 后启动，日志输出 `[Social] Loaded 2 friends, 1 targets`，无异常；测试文件已删除。
- 启动 30 秒：无 Java 异常（仅既有 OptiFine CTM 贴图缺失提示）。
- 注入包更新到 **B4.11** 并重新安装，B4.10 目录已清理。

### 未覆盖

- 写盘路径未做自动化验证：需要游戏内实际按中键或执行 `/friend add` 才能触发，逻辑与读盘对称。

## B4.10 — MCF 移植

移植 Myau 的 MCF（Middle Click Friend）：准星对着玩家时按鼠标中键，添加/移除好友。
好友名单直接写客户端现有 `FriendManager`，KillAura / AutoProjectiles / TargetComponent 立即生效。

- 只在游戏内生效：打开任意界面时直接忽略，避免背包里点中键误加好友；
- 与 AntiBot 的“Middle Click Bot”共用中键，两者同时开启时 MCF 让位，不会一次点击既加好友又标机器人；
- 提示走原始聊天通道，保留 `§` 颜色，不经过本地化包装。

### 查修

- 新增 `AntiBot#isMiddleClickBotEnabled()` 只读访问器，避免把 `middleClick` 改成 public；
- 中键事件来自 `MouseButtonComponent`，本身就是按下沿触发，无需额外去抖。

### 已知限制

- 好友名单当时没有落盘，只在当前会话有效（B4.11 已修复）。

### 回归

- 编译：BUILD SUCCESSFUL。
- 审计：**790 注册模块 / 0 重复注册 / 0 运行时别名冲突**（`OldWTap`、`LegacyManager` 未注册，不参与冲突）。
- 启动 30 秒：无 Java 异常（仅有既有的 OptiFine CTM 贴图缺失提示）。
- 注入包更新到 **B4.10** 并重新安装，旧版本目录已清理。

## B4.9 — FlagDetector 移植

移植 Myau 的 FlagDetector：收到 `S08PacketPlayerPosLook`（服务器拉回）时在聊天栏提示。

- 默认开启 **Filter Teleports**，只提示距离 ≤8 格的小幅拉回，避免进服/传送误报；
- 提示内容包含拉回距离；
- 1 秒内只提示一次，防刷屏。

### 查修

- Myau 在 Netty 线程直接发聊天；这里改为包到达时只记录距离，主线程 `PreUpdateEvent` 再发消息，避免跨线程操作聊天组件。
- 此版本 jar 没有 `ChatComponentText`，改用客户端自己的 `ChatUtil.b`。

### 回归

- 编译：EXIT=0。
- 审计：**789 模块 / 789 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.9** 并重新安装。

## B4.8 — InventoryClicker 移植

移植 Myau 的 InventoryClicker：

- 在箱子/背包等 `GuiContainer` 界面里按住左键，超过设定 tick 后每个 tick 重复点击当前鼠标位置；
- Ticks 默认 2，范围 0–20；
- 松开左键、关闭界面或关闭模块时立即重置计数。

实现方式：

- 此版本 `GuiContainer.mouseClicked` 是 public，可以直接调用，不需要 Myau 的 accessor Mixin；
- 鼠标坐标按当前界面宽高与 `displayWidth/Height` 换算。

### 已知限制

- 单人游戏打开背包会暂停游戏 tick，模块只在多人/未暂停时生效；Myau 同样依赖 Tick 事件。
- 连续点击等同于按住左键快速点，遇到确认类 GUI 会被快速确认，使用前注意。

### 回归

- 编译：EXIT=0。
- 审计：**788 模块 / 788 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.8** 并重新安装。

## B4.7 — AutoWalk 移植

移植 Myau/Komorebi 的 AutoWalk：

- AutoWalk：开启时持续按住前进键；
- AutoJump：开启时持续按住跳跃键；
- 关闭时读取 `GameSettings.isKeyDown` 的物理按键状态再还原，不会把玩家自己的按键卡死。

单模块实现，来源 Myau/Komorebi，没有拆 8 份薄壳。

### 查修

- 还原按键时区分“模块按下”和“玩家物理按下”，玩家仍按着前进/跳跃时不会被强行松开。
- `gameSettings` 为空（初始化/关闭阶段）直接返回，避免 NPE。

### 回归

- 编译：EXIT=0。
- 审计：**787 模块 / 787 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.7** 并重新安装。

## B4.6 — AutoSwap 移植（8 客户端）

按 Myau AutoSwap 实现：当前槽物品耗尽且槽位未变时，在快捷栏里找同物品或同类物品补上。

| 客户端 | 方块 | 投掷物 | 珍珠 | 剑/斧 | 工具 | 资源 |
|---|---|---|---|---|---|---|
| Zen / Vape / Myau / LiquidBounce | 是 | 是 | 是 | 是 | 是 | 是 |
| Expo / Loftily | 是 | 是 | 是 | 是 | 是 | 否 |
| Raven | 是 | 是 | 是 | 是 | 否 | 否 |
| Onyx | 是 | 否 | 是 | 是 | 是 | 否 |

实现细节：

- 只在“槽位没变、当前物品耗尽/为空”时触发，手动切槽不会抢；
- 扫描顺序为 current+1 … current+8，优先同物品，再按类别；
- 方块只接受源码白名单名称（stone/dirt/planks/wool/wood/glass 等）；
- 切槽走 `SlotComponent.setSlot`，会发 C09 同步服务器，而不是只改本地 `currentItem`。

### 查修与差异

- 此版本 jar 没有 `ItemPickaxe` / `ItemShovel` / `ItemFishingRod` 类，工具判定改为 `ItemTool + ItemHoe + ItemFlintAndSteel + 名称包含 fishing_rod`。
- 珍珠与投掷物分开判定，避免开关投掷物时把珍珠换成鸡蛋；Myau 原版把珍珠算在投掷物里。

### 回归

- 编译：EXIT=0。
- 审计：**786 模块 / 786 唯一 / 0 别名冲突**。
- 启动 30 秒：无 Java 异常。
- 注入包更新到 **B4.6** 并重新安装。

## B4.5 — AutoProjectiles 移植（8 客户端）

按 Myau AutoProjectiles 的状态机实现：0 空闲 → 1 切槽 → 2 转向 → 3 投掷 → 4 切回。

| 客户端 | 范围 | 数量 | 预判 | 队伍 | 仅武器 |
|---|---|---|---|---|---|
| Zen | 8.0 | 1 | 是 | 是 | 是 |
| Vape | 9.0 | 1 | 是 | 是 | 是 |
| Expo | 7.0 | 2 | 是 | 是 | 是 |
| Raven | 8.0 | 1 | 否 | 否 | 是 |
| Myau | 8.0 | 1 | 是 | 是 | 是 |
| Onyx | 6.0 | 1 | 是 | 是 | 是 |
| LiquidBounce | 10.0 | 1 | 是 | 是 | 是 |
| Loftily | 8.0 | 2 | 是 | 是 | 否 |

实现细节：

- 只选真实玩家，排除好友与同队；按距离排序取最近；
- 距离分段延迟（3.5 格 0ms、5 格 200ms、10 格 500ms、更远 800ms）；
- KillAura 开启且目标进入 3 格时让位给近战；
- 切槽/还原走 `SlotComponent`，投掷发 C08 + 挥臂；
- 预判用目标每 tick 位移乘距离做线性提前量，可关闭。

### 查修与差异

- 此版本 jar 没有 `ItemEgg` / `ItemSnowball` 类，改用 `Items.egg` / `Items.snowball` 比较。
- `ScoreboardTeam` 没有可用名称方法，队伍判定改为团队对象同一性比较。
- Weapon Only 只在空闲阶段检查，切槽后不会再因为手持鸡蛋而中断状态机。
- 未移植 Myau 的 SmartPredictor 与 ping 补偿，预判是简化线性模型；垂直下坠也没有额外补偿。

### 回归

- 编译：EXIT=0。
- 审计：**778 模块 / 778 唯一 / 0 别名冲突**。
- 启动 30 秒复测：无 Java 异常；45 秒那次是强制 kill 时机撞上崩溃报告类加载，jar 内 `CrashReport$1` 等类齐全，未复现。
- 注入包更新到 **B4.5** 并重新安装。

## B4.4 — HitSelect 移植（8 客户端）

按 Myau HitSelect 源码实现，发包层拦截 `C02PacketUseEntity(ATTACK)`：

| 客户端 | 默认模式 |
|---|---|
| Zen | Second |
| Vape | Criticals |
| Expo | Second |
| Raven | WTap |
| Myau | Second |
| Onyx | Criticals |
| LiquidBounce | WTap |
| Loftily | Second |

三种模式：

- **Second**：目标未受伤、双方距离 ≥2.5 且都在朝对方移动时，扣住这一下，让第二下先落地；
- **Criticals**：只在落地、刚受伤或正在下落时攻击；
- **WTap**：贴墙、没按前进或已经疾跑时才攻击。

实现细节：

- 只取消发包，不改本地攻击流程；排除火球与非生物目标；
- 移动方向用 `pos - lastTickPos` 归一化后与目标方向点积，夹角阈值 60°。

### 已知差异

- Myau 在扣住攻击时会临时把 KeepSprint 的 slowdown 设为 0 来修正击退；本版没有移植这段联动，
  因此 Second 模式下连续扣攻击时击退可能偏弱，下一轮可补。

### 回归

- 编译：EXIT=0。
- 审计：**770 模块 / 770 唯一 / 0 别名冲突**。
- 启动 45 秒：无 Java 异常。
- 注入包更新到 **B4.4** 并重新安装。

## B4.3 — ChestAura 移植（8 客户端）

按 Myau/Komorebi 的 ChestAura 行为实现底座，再做 8 个客户端参数版本：

| 客户端 | 范围 | 隔墙 | 延迟 | 转速 | 熔炉/酿造台 |
|---|---|---|---|---|---|
| Zen | 4.0 | 是 | 120ms | 120 | 是 |
| Vape | 4.5 | 是 | 100ms | 180 | 是 |
| Expo | 5.0 | 是 | 80ms | 180 | 是 |
| Raven | 4.5 | 否 | 150ms | 90 | 否 |
| Myau | 4.0 | 是 | 150ms | 180 | 是 |
| Onyx | 3.5 | 是 | 200ms | 60 | 否 |
| LiquidBounce | 4.5 | 是 | 100ms | 180 | 是 |
| Loftily | 4.0 | 是 | 120ms | 150 | 否 |

实现细节：

- 距离同时受模块 Range 与原版 `getBlockReachDistance()` 限制；
- 可隔墙或要求射线命中；开箱后记录坐标，大箱子两半一起记录；
- 服务器发 `S24PacketBlockAction(data2=1)` 或箱子 `numPlayersUsing>0` 时标记已开；
- KillAura 有目标、正在用物品、爬梯、打开 GUI 时暂停；
- 换世界清空记录，关闭模块清空记录。

### 查修

- `S24` 包在 Netty 线程处理，原实现会跨线程读世界；改为 `ConcurrentHashMap` 只记坐标，邻接箱子在主线程展开。
- 模块关闭后仍记录包 → 加 `isEnabled()` 门槛。
- 本版本 jar 没有 `C0APacketAnimation`，移除该分支，挥臂交给 `swingItem()`。
- `EnumFacing.HORIZONTALS` 在此 jar 是 private，改为显式四方向数组。

### 回归

- 编译：EXIT=0。
- 审计：**762 模块 / 762 唯一 / 0 别名冲突**。
- 启动 45 秒：无 Java 异常。
- 注入包更新到 **B4.3** 并重新安装。

## B4.2 — 深度查修

### 已确认并修复

- **ColumnClickGui 设置浮层被覆盖**：设置抽屉在列循环里绘制，会被右侧下一列面板盖住。改为所有列画完后最后绘制，并加点击阻断层，抽屉空白处不再点穿到下一列模块。
- **Eagle 潜行松不开**：`release()` 用 `KeyBinding.isKeyDown()` 读的是模块自己按下的状态，永远为 true；改为 `GameSettings.isKeyDown()` 读物理按键，并加 `gameSettings` 空保护。
- **Sprint 关闭后仍疾跑**：`onDisable` 同样误用 `isKeyDown()`，改为物理按键状态还原。
- **Performance 渲染距离可能变 0**：启动早期 `renderDistanceChunks` 异常时，`min(old, 6)` 可能得到 0；现在下限钳到 2。
- **BackTrack 队列无上限**：GUI 打开或卡顿时 PreUpdate 不跑，延迟包会无限堆积；加 2000 条上限，超出丢弃最旧一条。
- **InvManager 误丢有用物品**：黑名单移除 paper / sugar / gunpowder / slime_ball，只丢真正垃圾。
- **AutoHotbar Block 模式抢右键**：吃东西/喝药/拉弓时会被切到方块；现在手持食物、药水、弓时不抢。
- **BedBreaker 挖掘进度串台**：换床时没有清掉上一张床的 `curBlockDamageMP`；换目标时调用 `resetBlockRemoving()`。
- **VisionHud 除零**：目标 `maxHealth <= 0` 时血条比例会 NaN，现已钳制。
- **VisionClickGui 滑条除零**：数值 min==max 时比例会 NaN，已加保护。
- **GUI 裁剪坐标**：scissor 改用真实 `displayHeight`，避免缩放取整导致的 1px 偏移。

### 注入包

- Forge / OptiFine 注入包更新到 **B4.2**，已重新执行安装脚本写入 `libraries/.../B4.2`。

### 回归

- `./gradlew clientJar --offline`：EXIT=0。
- 审计：**754 模块 / 754 唯一 / 0 别名冲突**。
- 启动 50 秒：无 Java 异常，仅历史缺失纹理报错。

## B4.1 — Vape 页面补全 + 移植收尾 + 注入包更新

### ClickGUI 补全

- Vape 的 **Configs / Friends / Macros** 不再是装饰页签：
  - Configs：读取 `.minecraft/configs` 列表，点击直接加载配置；
  - Friends：读取好友列表，右键移除；
  - Macros：列出已绑定按键的模块，右键清除绑定。
- 页面切换走真实 `page` 状态，分类侧栏与搜索只在 Modules 页显示。

### 移植与修复

- `BedBreaker` 增加 4.5 格交互距离门控：超出距离只转向，不再发无效挖掘包。
- `FriendManager` 增加只读好友快照，供 GUI 使用，不暴露内部列表。
- Eagle 的潜行接管、Vision HUD 的 FPS/Ping/目标 HUD 复验通过。

### 注入包

- Forge / OptiFine 注入包更新到 **B4.1**：`forge-jarmod-package/AxtroxxClient-B4.1.jar`，
  `install.command` 与版本 JSON 同步更新；已重新执行安装脚本，写入 `libraries/.../B4.1` 并生成
  `Axtroxx-OptiFine-1.8.9` 版本配置（本机无 Forge 1.8.9，Forge 链仍未实机验证）。

### 回归

- `./gradlew clientJar --offline`：EXIT=0。
- 审计：**754 模块 / 754 唯一 / 0 别名冲突**。
- 启动 50 秒：无 Java 异常，仅历史缺失纹理报错。

## B4 — 帧率优化 + Nova Vision 视觉系统 + 功能移植 + Forge 注入包

### 帧率优化（针对 30 FPS）

- 新增 `Performance` 模块（默认开启）：
  - 渲染距离压到 6（只降不升），开启 VBO，粒子降到最低；
  - 关闭花哨图形、平滑光照、垂直同步；
  - 尝试写入 OptiFine 的 `ofFastRender / ofSmoothFps / ofSmoothWorld / ofChunkUpdates / ofTrees / ofDroppedItems`；
  - 每 5 秒复检一次，关闭模块时完整还原。
- `run/options.txt`：`useVbo=true`、`renderDistance=6`。
- `run/optionsof.txt`：`ofFastRender=true`、`ofSmoothFps=true`、`ofSmoothWorld=false`、`ofClouds=2`、`ofTrees=0`、`ofChunkUpdates=1`。
- 渲染热点限流：
  - XRay 40 tick 扫一次、最多 256 个矿；
  - BedESP 100 tick 扫一次、半径上限 32；
  - ItemESP / ChestESP 各最多 128 个；
  - Chams 64 个实体、ESP 96 个、Indicators / Nametags 32 个；
  - Trajectories 射线步数 150 → 90。

### Nova Vision 视觉系统（全新独立实现）

- `ui/vision/VisionTheme`：深空玻璃配色 + 青紫渐变，单开一套，不复用旧 ClickGUI。
- `VisionClickGui`：620×380 玻璃窗口、顶部渐变条、左侧分类图标栏、双列渐变开关卡片、右侧滑块/开关/模式设置抽屉、搜索、滚动、滑动条拖拽。
- `VisionHud`：左上渐变水印 + FPS/Ping、右侧模块列表、底部目标 HUD（血量渐变、距离、护甲）。
- 入口：主 `ClickGUI` 新增 `Vision` 模式，另有独立模块 `ClickGUI - Vision`。

### 功能移植（不是重写）

- `Eagle` 8 客户端：边缘自动潜行，只在手持方块 + 前进时接管，离开边缘立即松开。
- `BedBreaker` 8 客户端：10 tick 扫描最近床、自动切工具、转向、持续挖掘；超过 4.5 格只转向不发无效包。
- 计数：新增 17 个模块（Eagle×8、BedBreaker×8、Performance）+ 视觉系统 2 个入口，总计 **754 个已注册模块 / 0 别名冲突**。

### Forge 1.8.9 注入包

- 生成 `forge-jarmod-package/`：
  - `AxtroxxClient-B4.jar`（客户端 + 补丁版 MC + OptiFine 411 个类 + ViaVersion + macOS Display 补丁）；
  - `install.command`：自动检测 Forge / OptiFine / 原版 1.8.9，复制 jar 到 `libraries` 并生成版本 JSON；
  - `Axtroxx-Forge-1.8.9.json` 模板与安装说明。
- **说明**：本客户端替换 `net.minecraft.*` 类，无法做成 `mods/` 文件夹模组；Rise 官方 Forge 包同样是 library + inheritsFrom 的版本注入。本机未安装 Forge 1.8.9，因此 Forge 启动链未实机验证；已用 OptiFine 配置完成安装脚本验证。

### 回归结果

- `./gradlew clientJar --offline`：EXIT=0。
- 启动 55 秒：无 Java 异常；唯一报错仍是历史缺失纹理 `mcpatcher/ctm/default/empty.png`。
- 帧率：设置项与热点限流已落地，但无法在无人值守下代替你实测；进游戏看左上 Vision 水印的 FPS 即可对比。

## B3.4 — ClickGUI 继续对齐源码 + 查修

### ClickGUI 保真度修正

- **LiquidBounce**：补上 NightX 的真实 0.8235 缩放；首列改为源码里的 `x=253`、`y=30`、111 间距，而不是居中估算；面板可拖动；模块行左侧紫色条按启用状态区分亮度；右上角补 `-` 展开标记；scrollbar 裁剪坐标随缩放同步。
- **Vape**：搜索框真正参与过滤；选中模块时内容区自动让出 132px，卡片不再被设置侧栏盖住还能点到；窗口拖动改为按下头部才生效。
- **所有窗口布局**：修复拖动状态残留（松手后仍会跟着鼠标移动）。
- **所有列布局**：`scissor` 按主题缩放换算，LB 0.8235 下不再裁错区域。
- 从主 ClickGUI 里点开 `ClickGUI - 客户端` 时，先关闭主界面模块，避免两个 GUI 状态互相打架。

### 功能补充

- 新增单模块 `BlockHit`：命中瞬间发 C08 格挡，按客户端预设持续 1~4 tick 后发 C07 释放；只在手持剑时触发，关闭时强制释放。

### 本轮查修

- `AntiAFK` 的 Mixed 模式会直接切 `setSneaking` 且没有松手时机，容易永久潜行，已移除该行为。
- `NoHurtCam` 单模块的镜头/偏航预设逻辑复验通过（Zen/Raven/Onyx/LB 只清镜头，Expo/Loftily 只清偏航，其余两者都清）。
- 全量审计：**735 个已注册模块 / 735 唯一 / 0 别名冲突**。

### 回归结果

- `./gradlew clientJar --offline`：EXIT=0。
- `start.sh` 启动 50 秒：无 Java 异常；唯一报错仍是历史缺失纹理 `mcpatcher/ctm/default/empty.png`。

## B3.3 — ClickGUI 重做 + 视觉模块合并 + 目录清理

### 8 套 ClickGUI（不再只换颜色）

新增 `ui/click/styled` 界面框架与 8 个入口模块 `ClickGUI - 客户端`：

| 客户端 | 布局 / 源码依据 |
|---|---|
| Vape | 400x240 窗口、40px 头部、Modules/Configs/Friends/Macros 页签、搜索框、左侧分类、双列卡片、#EC812C 主色、#2E2D2F 启用底 |
| LiquidBounce | 纵向分类面板：100 宽、17px 黑色头、#1A1A1A 面板、#121212 行、紫色 #8E45AE 激活条、全小写、111 间距、y=30 |
| Zen | 118 宽面板、128 间距、y=36、青色 #2DE8CA、6px 圆角 |
| Raven | 105 宽面板、紫色 #9B59B6 |
| Myau | 92 宽窄面板、粉色 #FF9FF3、黑色半透明底 |
| Onyx | 380x250 窗口、Material 紫 #6750A4、12px 圆角 |
| Expo | 110 宽面板、青色 #00C8EB、8px 圆角、#191919 底 |
| Loftily | 430x270 窗口、#0A0A0A / #151515 / #4891F8、3px 圆角 |

所有界面共用同一套控件逻辑：模块开关、右键设置浮层、数值左右点击、模式循环、搜索、滚动、窗口拖动、ESC 关闭。

### 视觉模块合并

- 删除 8 个 `Zoom - 客户端` 包装，合并为单模块 `Zoom`：Preset 内置 8 客户端 FOV（LB 15 / Myau 18 / Expo 20 / Vape 25 / Zen 30 / Loftily 30 / Raven 35 / Onyx 40），另有 Custom 滑条与 Smooth。
- 删除 8 个 `FullBright - 客户端` 包装，统一使用已有 `FullBright`（Gamma / Effect 两种模式）。
- 新增单模块 `NoHurtCam`：Preset 合并 8 客户端做法（镜头 / 偏航 / 两者），不再是一堆重复模块。

### 目录清理

已移到废纸篓（可恢复）：
- `forge-jarmod-package/`（302 MB 旧打包产物）
- `run/crash-reports/`（历史崩溃日志）
- 根目录 `*.class`、根目录 `net/`、`org/` 重复补丁类
- `quartz_resize.py`、所有 `.DS_Store`

项目体积从约 885 MB 降到 583 MB。

### 回归结果

- `./gradlew clientJar --offline`：EXIT=0。
- 审计：**734 个已注册模块 / 734 唯一 / 0 别名冲突**。
- `start.sh` 启动 50 秒：无 Java 异常；缺失纹理与 GLSL 报错仍为历史问题。

## B3.2 — 第七批补族（56 个新模块）

### 新增功能族（8 客户端 × 7 = 56）

| 功能族 | 底座 | 模式 / 差异 |
|---|---|---|
| BackTrack | `BackTrackBase` | 延迟 S14 实体移动包 N 毫秒后回放，支持仅玩家；关闭/切世界强制清包 |
| BlockOverlay | `BlockOverlayBase` | 准星方块高亮，Alpha / Through Walls 可调 |
| FastUse | `FastUseBase` | 使用物品时额外发 C06 包，可选仅食物/药水 |
| AutoLog | `AutoLogBase` | Health / Player / Both 三种触发，调用 WorldClient 主动退服 |
| AntiFML | `AntiFMLBase` | 拦截 FML 握手/注册表广播，Handshake / All |
| FastBreak | `FastBreakBase` | 放大 curBlockDamageMP + 清零 blockHitDelay，可选忽略挖掘疲劳 |
| AutoBuff | `AutoBuffBase` | 按位掩码自动喝速度/力量/跳跃/抗火/隐身，剩余 10 秒内补喝 |

### 本轮修复

- **Nametags 缩放二次放大**：字号宽度先乘了一次 scale，渲染矩阵里又乘一次，scale≠1 时背景框严重偏宽。改为传未缩放宽度。
- **BackTrack 线程安全**：网络线程不再查询世界实体表，玩家过滤延迟到主线程回放时执行；世界为 null 时直接清空队列，避免退服 NPE。
- **AutoHotbar 选剑权重**：`getAttributeModifiers()` 在部分物品上取不到攻击伤害，改用 `ItemSword.getDamageVsEntity()`。
- 编译级修复：`Entity.getEntityId()` 正确拼写、`AxisAlignedBB` 只接受双 BlockPos 构造器。

### 回归结果

- `./gradlew clientJar --offline`：EXIT=0。
- 全量审计：**740 个已注册模块 / 740 唯一 / 0 别名冲突**。
- `start.sh` 冒烟启动 55 秒：无 Java 异常，唯一报错仍是历史缺失纹理 `mcpatcher/ctm/default/empty.png` 与 GLSL `u_diffuse_sampler`。

### 仍未覆盖

- Vape：BedBreaker、AutoAnchor、BlockHit（与 AutoBlock 重叠）、AutoQueue。
- Opai：混淆运行包，未反编译。
- Animations / NoHurtCam 等需要渲染注入的模块仍是单模块。

## B3.1 — 查修 + 补族（56 个新模块）

### 新增功能族（8 客户端 × 7 = 56）

| 功能族 | 底座 | 模式 / 差异 |
|---|---|---|
| AutoSoup | `AutoSoupBase` | 低血自动喝蘑菇汤，C08 触发，带毫秒延迟 |
| AutoFish | `AutoFishBase` | 鱼漂速度突变判咬钩，自动收杆 + 可选自动抛竿 |
| BowAimbot | `BowAimbotBase` | 拉弓时复用 RotationUtil 锁定 KillAura/最近目标 |
| AutoHotbar | `AutoHotbarBase` | Sword（按攻击伤害选剑）/ Gapple / Block 三种自动切栏 |
| AntiAFK | `AntiAFKBase` | Rotate / Jump / Mixed，仅在玩家未移动时触发 |
| Step | `StepBase` | 改写 stepHeight，支持 Only Sprinting，关闭精确还原 |
| Refill | `RefillBase` | 手持方块不足时从背包 shift-click 补快捷栏，Same / Any |

新增 8 个 `Step - 客户端` 包装，并补齐 `AutoSoup / AutoFish / BowAimbot / AutoHotbar / AntiAFK / Refill` 各 8 个客户端包装。

### 本轮修复

- **InvManagerBase 误丢方块**：原来用 `!ItemUtil.useful` 判定，会把火把、半砖、梯子等非满方块当垃圾丢掉。改为显式杂物黑名单（腐肉/蛛眼/骨头/线/羽毛/碗/木棍等）。
- **XRay 假矿**：区块卸载后旧坐标的方块变成空气，仍会按青金石颜色画框。渲染前重新校验方块类型，失效坐标直接跳过。
- **BedESP 假框**：同上，渲染前确认目标仍是 BlockBed。
- **AutoHotbar**：Block 模式在吃东西/喝药时也会抢切方块，已加 `isUsingItem()` 门控。
- **FastFall**：Multiply 模式指数叠加加 `-3.0` 下限（B3 已记录，本轮复验通过）。
- 全量审计：676 个已注册模块 / 676 唯一 / 0 别名冲突。

### 回归结果

- `./gradlew clientJar --offline`：EXIT=0。
- `start.sh` 冒烟启动 50 秒：ViaVersion / OptiFine 正常加载，无 Java 异常；GLSL `u_diffuse_sampler` 报错仍是历史着色器问题。

### 仍未覆盖（下一批目标）

- Vape：BackTrack、BedBreaker、AutoAnchor、Refill、BlockHit。
- Opai：混淆运行包，未反编译。
- FastBreak / Animations / BlockOverlay 仍是单模块，未做 8 客户端包装。

## B3 — 全客户端模块长程移植（5 轮已完成）

目标：把有源码客户端（Zen / Vape / Expo / Raven / Myau / Onyx / LiquidBounce / Augustus / Loftily）的模块按类别完整接入。
规则：模块命名 `模块名 - 客户端`；大版本 B2.1 → B3；每轮结束编译 + 静态查 bug + 记录。

### 第 1 轮：Combat / Ghost（88 个新模块）

新增 11 个功能底座，每个客户端一个独立包装（共 8 客户端 × 11 = 88）：

| 功能族 | 底座 | 模式 / 差异 |
|---|---|---|
| AntiKnockback | `AntiKnockbackBase` | Cancel / Reduce / Delay（延迟重投递 S12） |
| AutoBlock | `AutoBlockBase` | Packet（C07+C08 单次节流）/ Fake（仅本地） |
| Criticals | `CriticalsBase` | Packet（0.0625/0.0125/0 三连 C04）/ Jump |
| WTap | `WtapBase` | WTap / SprintReset / JumpReset，Delay + Duration |
| AutoClicker | `AutoClickerBase` | Min/Max CPS、Only Weapon、准星实体判定 |
| AimAssist | `AimAssistBase` | Range / FoV / Speed / Require Mouse / Players Only |
| AntiFireball | `AntiFireballBase` | 火球转向 + 3.2 格内攻击 |
| FakeLag | `FakeLagBase` | 移动包延迟（ms），只拦 C03 moving |
| KeepSprint | `KeepSprintBase` | Only Forward / Require Hunger |
| HitBox | `HitBoxBase` | Expand / Only Players（MouseOverEvent） |
| Reach | `ReachBase` | Distance / Activate Delay / Only Sprint |

每客户端参数按原客户端默认手感区分（例如 Myau 的 KnockbackDelay=Delay 20t、Zen 的 AntiKB=Cancel、Expo 的 FakeLag=300ms）。

### 本轮修复

- `FakeLagBase` 只延迟带位移的 C03，避免把落地包也扣住导致摔伤。
- `AutoBlockBase` 格挡包改为"进入格挡时发一次"，避免每 tick 发包触发 BadPackets。

### 第 2 轮：Movement（80 个新模块）

新增 10 个功能底座，每个客户端一个独立包装（8 客户端 × 10 = 80）：

| 功能族 | 底座 | 模式 / 差异 |
|---|---|---|
| NoSlow | `NoSlowBase` | Cancel / Custom / NCP / Legit，按食物/剑/弓/药水分物品放行 |
| Sprint | `SprintBase` | Legit（代按疾跑键）/ Omni（忽略饥饿与用物）/ Rage（移动即疾跑） |
| LongJump | `LongJumpBase` | Vanilla（速度乘倍率）/ Boost（固定水平速度）/ Glide（缓降） |
| HighJump | `HighJumpBase` | Vanilla（初速乘倍率）/ Custom（固定初速），走 JumpEvent |
| NoJumpDelay | `NoJumpDelayBase` | Always / Holding / Sprint + Only Ground |
| FastFall | `FastFallBase` | Multiply / Set，跳过水/岩浆/飞行/骑乘 |
| NoPush | `NoPushBase` | Always / Ground / Sneak，取消 PushOutOfBlockEvent |
| InvMove | `InvMoveBase` | Normal / Movement / Grim，GUI 内用物理按键覆盖 KeyBinding |
| TargetStrafe | `TargetStrafeBase` | Circle（只改视角）/ Adaptive（写 Strafe 速度），撞墙换向 |
| SafeWalk | `SafeWalkBase` | Always / Blocks / Sneak，写 EntityPlayer.crd 标记 |

每客户端默认值按其源码手感区分（例如 LiquidBounce 的 Sprint=Rage、NoPush=Always；Zen 的 NoJumpDelay=Always+Only Ground；Myau 的 TargetStrafe 开启 Behind）。

### 本轮修复

- 所有底座字段去掉 `final`：Java 不允许在构造器赋值前被 lambda 捕获（"可能尚未初始化变量"）。
- FastFall 的 Multiply 模式按指数叠加，速度会失控；后续加竖直速度下限保护（见第 5 轮）。

### 第 3 轮：Player / Exploit（80 个新模块）

新增 10 个功能底座，每个客户端一个独立包装（8 客户端 × 10 = 80）：

| 功能族 | 底座 | 模式 / 差异 |
|---|---|---|
| ChestStealer | `ChestStealerBase` | Loot / All，shift-click 搜箱，空箱 10 tick 后自动关闭 |
| InvManager | `InvManagerBase` | 按 ItemUtil.useful 丢弃垃圾，mode=4 整叠丢，可选仅背包界面 |
| AutoTool | `AutoToolBase` | 挖掘瞬间切最快工具，可选耐久 <2 不切 |
| FastPlace | `FastPlaceBase` | 压低 rightClickDelayTimer，可选仅方块 |
| GhostHand | `GhostHandBase` | 视线 0.1 格采样穿墙命中容器，不改实体/普通方块判定 |
| Timer | `TimerBase` | 改 aEg.timer.dzD，Only Moving / Only Ground 门控，关闭还原 1.0 |
| NoHitDelay | `NoHitDelayBase` | 清零 leftClickCounter，可选仅剑 |
| Blink | `BlinkBase` | BlinkComponent 压包，Pulse 定期放包，关闭强制 dispatch |
| AntiDebuff | `AntiDebuffBase` | 拦截 S1D（混淆名 af）负面效果包，All / Combat，可清本地已有 |
| AutoHeal | `AutoHealBase` | 低血吃金苹果 / 治疗药水，C08 触发，带毫秒延迟 |

### 本轮修复

- GhostHand 的 `MovingObjectPosition` 构造器实际签名是 `(Vec3, EnumFacing, BlockPos)`，不是 `(BlockPos, …)`，已修正。
- AntiDebuff 开启时先快照 potion effects 再删除，避免遍历时改集合触发 CME。

### 第 4 轮：Render / World（80 个新模块）

新增 10 个渲染底座，每个客户端一个独立包装（8 客户端 × 10 = 80）：

| 功能族 | 底座 | 模式 / 差异 |
|---|---|---|
| Chams | `ChamsBase` | 实体半透明包围盒，可穿墙（GL_DEPTH_TEST 开关） |
| XRay | `XRayBase` | 半径扫矿 + 可选视线连线，7 种矿石开关，MutableBlockPos 复用 |
| ItemESP | `ItemESPBase` | 掉落物方框，可过滤垃圾（ItemUtil.useful） |
| Trajectories | `TrajectoriesBase` | 弓/珍珠/雪球/蛋/药水抛物线，逐段方块射线检测 |
| BedESP | `BedESPBase` | 扫描 BlockBed，40 tick 刷新，床高 0.5625 单独处理 |
| ChestESP | `ChestESPBase` | loadedTileEntityList 直读箱子/末影箱，零方块扫描 |
| Indicators | `IndicatorsBase` | ProjectionComponent 投影，血条红→绿插值 + 可选护甲条 |
| Nametags | `NametagsBase` | 自绘名牌（名字 + 血量），支持 0.5~2.0 缩放 |
| Zoom | `ZoomBase` | FOV 缩放，可平滑，关闭精确还原 |
| FullBright | `FullBrightBase` | gamma 全亮，开关保存/还原旧值 |

### 本轮修复

- **ESPBoxBase 坐标 bug**：原实现把实体包围盒 offset 到原点再交给 drawBoundingBox，而 drawBoundingBox 内部会再减相机坐标，导致方框画在错误位置。已改为直接传世界坐标。
- Trajectories 的"仅瞄准"判定误用了攻击键 `cgK`，改为使用键 `cgI`。
- XRay / BedESP 扫描改用 `BlockPos.MutableBlockPos`，避免每秒几十万次 BlockPos 分配造成 GC 卡顿。
- 所有渲染底座的颜色字段去掉 `final`，修复 "可能尚未初始化变量" 编译错误。

### 第 5 轮：补齐 + 回归（35 个新模块）

- 补齐既有家族的客户端缺口：Flight（Vape/Raven/Onyx/Loftily）、Speed（Loftily）、NoFall（Loftily）、AntiVoid（Vape/Raven/Onyx/Loftily）、Scaffold（Loftily）。
- 新增 `AutoArmorBase` + 8 客户端：按 ItemUtil 比较同类型护甲，shift-click 自动换装。
- 新增 `AutoTotemBase` + 8 客户端：副手槽 45 交换补图腾，用注册名查找兼容 1.8 / ViaVersion。
- 新增 `AutoPearlBase` + 8 客户端：低血自动扔珍珠，C08 触发，带毫秒延迟。

### 本轮修复

- 移除 `ModuleManager` 中重复注册的 `NoFall`（同一模块注册两次）。
- FastFall 的 Multiply 模式加 `-3.0` 竖直速度下限，防止指数叠加变成瞬移。
- 全量模块审计：628 个已注册模块 / 628 唯一 / 0 别名冲突；8 个历史遗留类（OldWTap、LegacyManager、LegacyBreaker、OldBreaker、NoPitchLimit、ProximityVoiceChat、Data 等）保持未注册。

### 回归结果

- `./gradlew clientJar --offline`：EXIT=0，产物 `build/dist/axtroxx-client.jar`（86 MB）。
- `start.sh` 冒烟启动 60 秒：OptiFine 纹理重载、ViaVersion 3/3 平台加载完成，无 Java 异常；日志中的缺失纹理与 GLSL `u_diffuse_sampler` 报错为启动器/着色器历史问题，不影响进游戏。
- 未完成：Opai 为混淆运行包，未做完整反编译；Vape 的个别小众模块（AutoAnchor / BowAimbot / BackTrack / BedBreaker / AutoFish / AutoHotbar）尚未逐行移植。

### 已知问题 / 待办

- 自动化只保证编译通过；游戏内行为需实机验证（尤其 AutoBlock / Criticals 的包序、GhostHand 的容器白名单）。
- XRay / BedESP 全量扫描在低配机上仍有峰值开销，必要时可把 Range 调小。


