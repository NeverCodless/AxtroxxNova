# 移植状态清单

参考来源：`Augustus / RavenB4 / Myau`（仅仓库内允许的开源副本）。
命名约定：`模块名 - 来源`；不同来源的同名模块按变体分别保留。

## 近期新增（2026-12）

| 模块 | 来源 | 说明 |
|---|---|---|
| SpeedMine | Myau | blockHitDelay + curBlockDamageMP 下限 |
| FastUse | Augustus | Packet / NewPacket 补包（TimeManipulation/Grim 未复刻） |
| TntESP | Augustus | 爆炸球 + 致死半径 + 伤害估算 |
| KillMessage | Augustus | 死亡消息识别 + 延迟回复 |
| Model | Augustus | HUD 玩家模型预览 |
| Line | Augustus | 移动轨迹 + 旋转可视化 |
| Spammer | Augustus | 多消息轮换 + #player/#random |
| PartySpammer | Augustus | 批量 /party invite |
| ExploitFixer | Augustus | packet 级崩溃防护 |
| OldNotification | Augustus | 模块开关通知（Basic 样式；Windows 托盘未复刻） |
| AquaMessenger | Augustus | 聊天安全提示 |
| PotionEffects | Myau | 药水效果列表 HUD |
| GoldSpawnTimer | Augustus | BedWars 金锭倒计时（不改客户端语言） |
| PlayerESP | RavenB4 | Box/2D/环 + 血条（着色器轮廓未复刻） |
| MurdererFinder | Augustus | MM 凶器识别 + 提示音（授权校验未复刻） |
| InvCleaner | Augustus | 背包内保留同类最优武器/工具/护甲/弓 |
| ThrowRod | Augustus | KillAura 有目标时静默甩竿（C09/C05/C08 组包） |
| Jump45 | RavenB4 | 45° 跳（rotationController 已用 RotationComponent 替代） |
| NoCameraClip | RavenB4 | 相机穿墙（FOV/距离直改） |
| AntiObbyTrap | LeaderClient | 黑曜石陷阱检测 |
| InventoryCleaner | Augustus | 背包内保留同类最优武器/工具/护甲/弓，ItemUtil 比较 |

## 因钩子/基建限制未移植

| 模块 | 来源 | 原因 |
|---|---|---|
| Hotbar / MiniMap / ChunkAnimator / SkeletonESP / BlockTraceESP | Augustus | 需要 GuiIngame / RenderChunk / RenderBlock 等渲染钩子；本工程 `MinecraftPatcher` 只注 `Minecraft.class` 固定钩子 |
| MotionBlur / Shadow / Blur / CustomGlint / CustomItemPos / CustomFireHeight | Augustus | 需要 Framebuffer / RenderItem / 方块渲染层钩子 |
| NoArmorOverlay / NoPotionParticles / ViewClip | Augustus / Myau | 需要 RendererLivingEntity / VisGraph / World.rayTrace 的 Mixin（AntiObbyTrap 已移植） |
| Emojify / CustomName / Protector | Augustus | 依赖精灵资源 / 名称渲染 / 坐标改写的 Mixin |
| TimeManipulation / RotationHandler / SmartClicking | Augustus | 依赖其私有 Timer / rotationController / 点击引擎 |
| BedAura / AntiCheat / SpeedBuilders / Jappylay / CuteVisuals | RavenB4 | 依赖其 BlockBreaker / Hypixel / 脚本运行时 / 精灵资源等重基建 |
| Profile / Settings / ScriptManager / ChatCommands / CommandLine | RavenB4 | 客户端配置/脚本基础设施，不是独立玩法模块 |
| AutoRodNew / AutoEagle | RavenB4 / Augustus | 依赖静默切槽 / BridgeClickController（Jump45 / ThrowRod 已移植） |
| AutoReport / Lag | Augustus | 批量 `/report` 类滥用模块，未移植 |
| SumoFences / DuelsStats / Weather(雷击) | RavenB4 / Augustus | 特定服务器地图坐标 / 外部 HTTP / WorldServer 反射 |
| SnapTap / Barriers / BrightPlayers / CameraNoClip / SwingAnimation / BlockAnimation 等 | Augustus | 参考实现为空壳，或效果完全在其 Mixin 内 |

## 验证状态

- 静态：Nova 编译、Forge 打包、全类加载校验、注册/别名/取值静态检查（见 `scripts/check_jar.py`）、CI。
- 未实机：无图形环境，未启动真实 Forge 客户端做玩法验证；上线前建议在测试服实际过一轮模块。

## 维护约定

- 新增模块：`@ModuleInfo` 唯一别名 → `ModuleManager` 注册 → 构建 → `scripts/check_jar.py` → 更新 CHANGELOG → `scripts/publish.sh`。
- 发布前检查（`scripts/check_jar.py`）包含 8 道门禁：注册类打包、别名冲突、首别名唯一（配置键）、`BoundsNumberValue`/`NumberValue` 边界与步长、`ModeValue` 默认值、`@ModuleInfo` 存在、描述 i18n 键存在、语言包覆盖、Category 键、死设置、Netty 线程写玩家字段。CI 随构建执行。
