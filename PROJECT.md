# BlackAnnin's Statistics — 项目完整文档

> 面向本项目的**全部内容说明**：功能、架构、每个文件的代码作用、核心机制原理、数据格式、配置项、注意事项、开发与修改指南、历史 bug 与教训。
> 配套文档：[README.md](README.md)（使用说明）、[ARCHITECTURE.md](ARCHITECTURE.md)（架构简述）、[TESTPLAN.md](TESTPLAN.md)（测试清单）。

---

## 目录

1. [项目概述](#1-项目概述)
2. [架构分层与目录结构](#2-架构分层与目录结构)
3. [每个文件的代码作用](#3-每个文件的代码作用)
4. [核心机制原理](#4-核心机制原理)
5. [数据文件格式](#5-数据文件格式)
6. [配置项完整说明](#6-配置项完整说明)
7. [UI 结构说明](#7-ui-结构说明)
8. [已知限制与注意事项](#8-已知限制与注意事项)
9. [开发指南：环境、构建与常见修改](#9-开发指南)
10. [历史 bug 修复记录与教训](#10-历史-bug-修复记录与教训)
11. [测试清单](#11-测试清单)
12. [后续路线](#12-后续路线)

---

## 1. 项目概述

**BlackAnnin's Statistics** 是一个 Minecraft 1.21.1（NeoForge 21.1.x）的**纯客户端**统计模组。

- 统计所有原版数据：游玩时长、方块破坏/放置、生物击杀/被击杀、物品合成/使用/损坏/拾取/丢弃、各类移动距离、死亡次数等全部原版统计项；任何模组注册的方块/物品/生物自动纳入。
- 按三级视图查看：**全局 / 单人游戏（每个存档）/ 多人游戏（每个服务器）**，支持多玩家档案（多 ID）切换。
- **全程无感自动保存**，数据为本地明文 JSON，永不联网。
- **服务端零行为**：所有功能仅客户端生效；服务端不装此模组也完全兼容（多人数据来自客户端采集）。
- **"本次游玩"小窗**：会话增量实时展示（时长/放置/破坏/拾取/合成/死亡/击杀），四角落可调、透明度可调、每项可单独开关；默认仅界面打开时显示，F9 常显于游戏画面；离开世界自动归零。
- **统计置顶**：任意条目右键置顶（金星标记、置顶区恒排最前），置顶数据跨存档/服务器/游戏端共享。
- 与 FTB Ultimine 等连锁类模组兼容（见 §8）。

**许可**：MIT（见 LICENSE）。工程模板源自 NeoForged MDK（其模板文件为 MIT）。

---

## 2. 架构分层与目录结构

```
com.blackannin.statistics
├── BlackAnninsStatistics.java        通用 @Mod 入口（仅注册 CLIENT 配置；服务器零行为）
├── BlackAnninsStatisticsClient.java  客户端 @Mod 入口（装配存储目录/事件/配置界面）
│
├── stat/                             ★ 核心数据结构（纯 Java，无 MC 依赖，可移植）
│   ├── StatSnapshot.java             统计快照：类型id → 目标id → 值（long）；求和/取最大/差值
│   ├── LocationStore.java            "位置×档案"存储单元：meta + 快照 + 合并逻辑
│   ├── StoreMeta.java                元信息：位置/档案/会话数/时间戳/曾用名
│   └── LocationKind.java             SINGLEPLAYER / MULTIPLAYER 枚举
│
├── storage/                          存储层（仅依赖 Gson）
│   ├── StoragePaths.java             数据目录解析（固定路径→回退链）+ 各文件路径
│   ├── StoreIO.java                  JSON 读写（异步原子写、损坏隔离、迁移）
│   ├── ProfileIndex.java             统一索引文件：档案信息 + 置顶数据
│   └── (旧 PinnedStore 已并入 ProfileIndex)
│
├── session/                          会话层（MC 客户端 API）
│   ├── SessionTracker.java           ★ 核心：会话生命周期、采集、落盘调度
│   ├── ClientStatsBridge.java        MC 统计 ↔ 快照的读写桥（单人/多人统一入口）
│   ├── SessionStats.java             "本次游玩"小窗的数据源（基线+增量）
│   └── PlayLocation.java             位置标识（存档名/服务器地址 + 目录名安全化）
│
├── query/                            查询层
│   └── StatsRepository.java          扫描数据目录、按范围聚合、删除
│
├── ui/                               展示层（全部 Screen/Widget）
│   ├── StatisticsHubScreen.java      统计中心（全局/单人/多人/管理 四分区）
│   ├── StatsViewScreen.java          单个范围的统计视图（内嵌浏览器）
│   ├── StatsBrowser.java             通用统计浏览器组件（分类/搜索/排序/置顶）
│   ├── LocationListWidget.java       位置列表（存档/服务器条目）
│   ├── ProfileSelectorScreen.java    档案选择器（多 ID）
│   ├── UiFormat.java                 数值格式化（时间/距离/人性名称）
│   └── VanillaStatsGate.java         "原版统计"按钮的放行标记
│
├── client/                           客户端接线
│   ├── ClientEvents.java             事件桥（tick/进出世界/放置确认/界面接管/配置诊断）
│   └── SessionHud.java               "本次游玩"小窗（双渲染路径 + F9）
│
├── command/BasCommands.java          /bas 客户端命令（open/vanilla/status/testplace/resync/dir）
├── config/BasClientConfig.java       CLIENT 配置定义（ModConfigSpec）
└── storage/（同上）
```

资源：`src/main/resources/assets/blackannins_statistics/lang/{en_us,zh_cn}.json`（94+ 键）。

分层原则：**stat/storage 不 import 任何 Minecraft 类**（仅 Gson），移植 Fabric/新版本时直接搬运；平台差异集中在 `session/ClientStatsBridge`、`client/ClientEvents`、`ui/` 与入口类。

---

## 3. 每个文件的代码作用

### 3.1 入口

| 文件 | 作用 |
|---|---|
| `BlackAnninsStatistics` | 通用 `@Mod`。**只注册 CLIENT 配置**（服务器上也构造但不做任何事——保证"服务端零行为"）。 |
| `BlackAnninsStatisticsClient` | 客户端 `@Mod(dist=CLIENT)`。`onClientSetup` 中：① 按配置初始化 `StoragePaths`；② 把 `ClientEvents` 注册到游戏事件总线；③ 注册配置界面工厂。 |

### 3.2 client/（事件接线）

**`ClientEvents`** —— 所有游戏事件的接线（游戏总线）：

| 处理器 | 事件 | 作用 |
|---|---|---|
| `onClientTick` | `ClientTickEvent.Post` | 驱动 `SessionTracker.tick()`；推进放置确认；F9 按键消费 |
| `onRightClickBlock` | `PlayerInteractEvent.RightClickBlock` | **放置采集第一步**：记录放置意图（见 §4.2） |
| `processPendingPlacements` | （tick 内调用） | **放置采集第二步**：确认位置真实变化后计数 |
| `onLoggingOut` | `ClientPlayerNetworkEvent.LoggingOut` | 会话结束：最终落盘（flushAndWait ≤2s） |
| `onScreenOpening` | `ScreenEvent.Opening` | 接管原版"统计信息"按钮 → 打开统计中心（可配置关闭） |
| `onScreenRenderPost` | `ScreenEvent.Render.Post` | 界面路径的小窗渲染（模糊之后，pose 重置为绝对坐标） |
| `onRenderHud` | `RenderGuiEvent.Post` | 游戏画面路径的小窗渲染（仅无界面时，需 F9 开启） |
| `onScreenRenderPost` | `ScreenEvent.Render.Post` | 界面路径的小窗渲染（模糊之后 + pose 重置） |
| `onConfigLoading/Reloading` | `ModConfigEvent.*` | 配置加载/重载诊断日志 |
| `onGameShuttingDown` | `GameShuttingDownEvent` | 退出游戏兜底落盘 |
| `onRegisterClientCommands` | `RegisterClientCommandsEvent` | 注册 `/bas` |

**`SessionHud`**（MOD 总线）——"本次游玩"小窗：
- `onRegisterKeys`：注册 F9 切换键（可在控件设置改键）；
- `onConfigLoading/Reloading`：配置加载/重载诊断日志（MOD 总线事件，游戏总线的类收不到）；
- `render(g, inGame)`：渲染小窗，两条互斥路径由 `ClientEvents` 分发——
  - `inGame=true`：正常游戏画面（需 F9 开启常显）；
  - `inGame=false`：界面打开时在背景模糊之后渲染（不受界面模糊影响），并 `pose.setIdentity()` 重置坐标（防其他模组 Screen 的残留变换导致位置漂移）；
- 行内容按配置开关过滤（8 项）；背景透明度与四角落按配置。

### 3.3 session/（会话层）

**`SessionTracker`**（单例）——整个采集系统的心脏：

- `tick()`：玩家在世界中 → 确保会话（`beginSession`）→ 多人时定期发统计同步包 → 周期采集落盘；
- `beginSession()`：解析位置（存档名/服务器地址）→ 从磁盘载入 `LocationStore` → 记录放置基线 → `sessions+1` → 会话统计重置；
- `captureAndFlush()`：**周期保存**——读原版统计快照 → 合成现实时长增量 → 合成放置（**载入基线+会话增量**，与内存累计解耦，杜绝重复叠加）→ 重置检测 → `mergeMax` 合并 → **深拷贝后异步落盘**（避免与主线程确认的数据竞争）；
- `onLeave()` / `onShutdown()`：退出世界/关游戏时最终落盘并等待写入完成；
- `onBlockPlaced(blockId)`：放置确认回调——**累加进 `sessionPlaced`**（会话增量，供落盘合成与 HUD/明细）；
- `liveStoreForCurrentLocation()`：UI 实时数据 = 磁盘累计 + 会话增量 + 实时时长；
- `sessionPlacedView/Total`：会话放置明细/合计（`/bas status` 与 HUD）。

**`ClientStatsBridge`** —— 与原版统计系统的唯一桥梁：

- `readCounter(StatsCounter)`：遍历原版 9 大统计类型注册表，读出全部非零项转为 `StatSnapshot`（模组内容自动覆盖）；
- `requestStatsSync()`：多人下发送原版 `REQUEST_STATS` 封包（与打开原版统计界面相同），让服务器把统计同步给客户端；
- `singleplayerCounter()`：单人直读集成服务器的 `ServerPlayer.getStats()`；
- `resolveLocation()`：解析当前位置（单人=存档目录名；多人=服务器地址+名称）。

**`SessionStats`** —— "本次游玩"小窗数据源：

- 进入世界时开始计时；**5 秒后固定原版统计基线**（等服务器把全量统计同步到客户端）；
- `vanillaDelta()`：当前计数器 − 基线 = 会话增量（**缓存 500ms**，避免每帧遍历注册表）；`vanillaDeltaSum(type)`：走同一缓存的类型合计（HUD 破坏/拾取/合成行使用）；
- 离开世界即归零（HUD 与会话统计同步重置）。

### 3.4 stat/ 与 storage/

**`StatSnapshot`**：`TreeMap<类型id, TreeMap<目标id, 值>>`。核心操作：`put`（≤0 忽略）、`mergeMax`（逐项取大——历史只增不减）、`sum`（跨位置聚合）、`minus`（会话差值）、`typeSum`（某类型合计）。

**`LocationStore`**：`meta + stats`。`mergeSnapshot(newer)`：`mergeMax` 合并 + 刷新时间戳。

**`StoreIO`**：
- `read(file)`：读 JSON → 迁移旧键（如裸键 `real_play_time` → 全 id）→ 损坏文件移入 `backups/` 并返回 null；
- `writeAsync(file, store)`：**调用方先深拷贝**，IO 线程序列化为缩进 JSON，先写 `.tmp` 再原子 rename；
- `flushAndWait(timeout)`：退出时等待写完；
- 单线程 daemon executor，游戏主线程永不阻塞。

**`StoragePaths`**：目录解析（见 §5）。首次 `init` 创建目录；固定路径不可写时回退 GAMEDIR。

**`ProfileIndex`**：统一索引文件 `profiles.json`——档案（UUID→曾用名/最后位置）+ **置顶数据**（分类→置顶键）。`copy()` 提供深拷贝给 IO 线程。

### 3.5 query/

**`StatsRepository`**：
- `listLocations(kind)`：扫描目录聚合位置摘要（含现实时长合计）；
- `aggregate(kind, profileId)` / `aggregateLocation(...)`：跨位置/单位置聚合。**当前会话位置用实时数据并跳过该档案的磁盘文件**（防双重计数）；
- `deleteLocation/deleteProfileData/deleteAll`：管理页删除。

### 3.6 ui/ 与 command/、config/

- `StatsBrowser`：可复用的统计浏览器（通用/方块/物品/生物分类 + 搜索 + 点列头排序 + 行置顶）；
- `StatisticsHubScreen`：四分区统计中心 + 管理页（显示数据目录、删除位置/全部）；
- `StatsViewScreen`：单范围视图（内嵌浏览器 + 档案切换 + 刷新）；
- `ProfileSelectorScreen`：档案切换 + 按档案删除；
- `BasCommands`：`/bas open|vanilla|status|testplace|resync|dir`；
- `BasClientConfig`：全部 CLIENT 配置定义（见 §6）。

---

## 4. 核心机制原理

### 4.1 累计快照（一切统计的基础）

每个"位置×档案"保存一份**原版统计的累计值**（与存档内 `stats/<uuid>.json`、服务器统计界面数据同构）：

- **合并 = 逐项取最大（mergeMax）**：历史只增不减；服务器重置统计后本地保留历史并标记 `serverStatReset`；
- **全局 = 各位置求和**：天然满足"新旧数据并存、可单独查看、可叠加"；
- **崩溃恢复**：丢的最后一个保存周期在下次进入时由累计差值自动补上；
- **手工编辑/删除某个 JSON**：聚合自动保持一致。

### 4.2 方块放置的确认式采集（无原版数据，纯客户端）

原版统计系统**没有**"方块放置"数据（`ITEM_USED` 不含放置）；NeoForge 的 `EntityPlaceEvent` 只对末影人等实体放置触发，**玩家放置不触发**。因此自研两步确认：

```
右键（手持方块）
  → RightClickBlock 事件：用原版 BlockPlaceContext 算出真实目标格
    （与原版一致：草丛原地替换、侧向偏移等），记录 意图(pos, 方块, 旧状态, 40tick 过期)
  → 之后每个客户端 tick 检查：目标格真的变成了手持方块且状态有变化？
    （单人=客户端预测；多人=服务器确认包；两者都认）
  → 确认 → 该方块放置 +1；2 秒内未确认 → 丢弃不计数
```

- 确认**即直接累加**（不再由周期捕获二次合并——见 §10 教训 #2）；
- 创造/生存、单人/多人全部适用；
- 发射器/活塞等机械放置不计（只统计玩家本人）。

**陷阱记录**：`PlayerInteractEvent.getItemStack()` 在 1.20.5+ **恒返回空**，必须 `player.getItemInHand(hand)` 读手持。

### 4.3 现实时长与游戏内时间的区分

> 速查：`现实` = 墙钟（装模组后）；`游戏内` = 游戏刻（服务器原版统计，含装模组前历史）。两者与"游戏内一天（20 分钟昼夜循环）"无关。

| 名称 | 口径 | 计时方式 |
|---|---|---|
| **现实游玩时长** | 真实墙钟时间（模组安装后） | 进入世界到离开的毫秒数，周期并入快照（增量消费后重置基准，无重复叠加） |
| **游戏内游玩时长** | 游戏刻计量（原版统计） | 服务器/世界的 tick 计数，服务器长期开机或挂机时会远大于现实时长 |

- 显示格式：最高到小时粒度——中文 `X小时Y分`，英文 `Xh Ym`；不出现"天"。
- 通用页的原版 TIME 统计名有"游戏内"前缀（**代码级强制**，不依赖语言覆盖），且增量口径下同样明确。

### 4.4 "本次游玩"会话统计（小窗）

- 进入世界 → **5 秒后固定原版统计基线**（等服务器的全量统计同步）→ 小窗显示 `当前 − 基线`；
- 离开世界/关闭客户端 → 归零；
- **只读展示**，与主体累计数据完全解耦；
- 渲染双路径互斥：无界面走 `RenderGuiEvent.Post`（需 F9 开启）；界面打开走 `ScreenEvent.Render.Post`（**在背景模糊之后**绘制，不受界面模糊影响），并 `pose.setIdentity()` 重置坐标（防其他模组 Screen 的残留变换导致位置漂移）。

### 4.5 多人采集（合规）

- 单人/局域网：直读本机集成服务器内存计数器（零 IO）；
- 多人：发送**与打开原版统计界面完全相同**的原版封包（`REQUEST_STATS`），读取服务器返回的数据；不注册任何自定义网络通道，服务端无需安装本模组；
- 服务器若禁用统计请求，则该位置数据与原版统计界面同样受限。

### 4.6 放置计数的"基线+会话增量"模型（防重复叠加）

落盘值恒等于：`会话开始时磁盘基线 + 本会话确认增量`。与内存累计值解耦——**无论捕获多少次、无论跨多少会话，都不会重复叠加**（见 §10 教训 #2）。

---

## 5. 数据文件格式

```
<数据目录>/                                    默认 C:\Users\ASUS\AppData\Roaming\.minecraft\blackannins_statistics\
├── profiles.json                              统一索引：档案信息 + 置顶数据（可删，可重建）
├── backups/                                   损坏文件隔离区
└── data/
    ├── singleplayer/<存档名>/<UUID>.json
    └── multiplayer/<host_端口>/<UUID>.json
```

`<UUID>.json` 结构（明文可编辑）：

```json
{
  "meta": {
    "format": 1,
    "kind": "multiplayer",
    "locationId": "p86.example.com_25565",
    "displayName": "Minecraft服务器",
    "address": "p86.example.com:25565",
    "profileId": "<玩家UUID>",
    "profileNames": ["Steve"],
    "firstSeen": 1794162659610,
    "lastSeen": 1794851567132,
    "sessions": 8,
    "serverStatReset": false
  },
  "stats": {
    "minecraft:custom": {
      "minecraft:play_time": 23017435,
      "minecraft:deaths": 12
    },
    "minecraft:mined": { "minecraft:stone": 87310 },
    "blackannins_statistics:placed": { "minecraft:stone": 40998 },
    "blackannins_statistics:custom": { "blackannins_statistics:real_play_time": 77778596 }
  }
}
```

键说明：类型id `minecraft:mined/crafted/used/broken/picked_up/dropped/killed/killed_by/custom` + 模组自有类型 `blackannins_statistics:placed`（放置）与 `blackannins_statistics:custom`（现实时长等）。值为 long。

---

## 6. 配置项完整说明

文件：`config/blackannins_statistics-client.toml`（模组配置界面亦可修改）。

| 配置项 | 默认 | 说明 |
|---|---|---|
| `replaceVanillaStatsScreen` | true | 接管原版"统计信息"按钮 |
| `saveIntervalSeconds` | 60 | 自动保存间隔（10-3600） |
| `syncIntervalSeconds` | 30 | 多人统计同步间隔（5-600） |
| `dataDirectoryOverride` | "" | 数据目录覆盖（绝对路径，留空用默认） |
| `aggregateAllProfilesByDefault` | false | 全局页默认合计所有档案 |
| `sessionHudEnabled` | true | 启用"本次游玩"小窗 |
| `sessionHudBackgroundOpacity` | 56 | 小窗背景不透明度（0=全透明，100=不透明） |
| `sessionHudCorner` | TOP_LEFT | 小窗锚定的角落（配置界面按语言显示"左上/右上/左下/右下"） |
| `sessionHudShowRealTime` | true | 小窗：现实时长（墙钟） |
| `sessionHudShowGameTime` | true | 小窗：游戏内时长（游戏刻） |
| `sessionHudShowPlaced` | true | 小窗：放置方块 |
| `sessionHudShowMined` | true | 小窗：破坏方块 |
| `sessionHudShowPickedUp` | true | 小窗：拾取物品 |
| `sessionHudShowCrafted` | true | 小窗：合成物品 |
| `sessionHudShowDeaths` | true | 小窗：死亡次数 |
| `sessionHudShowMobKills` | true | 小窗：击杀生物 |

---

## 7. UI 结构说明

- **统计中心**（接管原版"统计信息"）：四分区
  - **全局**：所有位置的合计（内嵌 StatsBrowser）；
  - **单人游戏 / 多人游戏**：位置列表（"全部合计"+每个存档/服务器），点入单范围视图；
  - **管理**：数据目录路径、刷新、删除位置、删除全部（均带确认）。
- **StatsBrowser**（可复用组件）：通用/方块/物品/生物四分类 + 搜索（名称或 id）+ 点列头排序（升/降切换）+ **右键条目置顶**（金星标记、置顶区恒排最前，数据跨端共享）。
- **档案选择器**：右上角档案按钮进入；切换单档案/全部合计；可按档案删除全部数据。
- **本次游玩小窗**：见 §4.4；四角落可调（§6）、背景透明度可调、内容逐项开关；时长区与计数区之间有分隔线；界面打开时在背景模糊之后渲染（不受界面模糊影响）。
- 每个统计页均有"原版统计"按钮（`VanillaStatsGate` 防接管死循环）。

---

## 8. 已知限制与注意事项

1. **多人放置采集**：放置计数是客户端确认式采集，多人服务器的其他玩家不会计入（只统计你自己）；服务端无需装模组。
2. **FTB Ultimine 连锁**：一次右键放置 N 个方块 = 计数 +N（按方块数计）；连锁挖掘同理进入原版统计（服务端执行）。
3. **存档改名/服务器换域名**会识别为新位置（数据可手工合并——文件是明文 JSON）。
4. **多端同玩**：多个游戏实例共用固定数据目录，数据会合并；同一时刻只在一个端游玩避免互相覆盖。
5. **统计同步**：多人下破坏等原版统计依赖服务器同步（进服约 1-2 秒内完成）；服务器禁用统计请求时数据与原版统计界面同样受限。
6. **模组统计的翻译**：其他模组注册的自定义统计若无中文语言条目，会显示英文回退名（如 `Items Inserted (somesmod)`）——发现新键名可提交给本模组补充中文。
7. **配置生效**：配置修改即时生效（NeoForge 动态重载）；若遇到不生效，先确认游玩端 jar 是最新版（见 §9），再看日志中的 `[BAS] 配置已重载` 行。
8. **历史数据**：重复叠加 bug（§10 #2）造成的虚高无法追溯修正，可在管理页删除重录。
9. **时间口径速查**：`现实时长` = 墙钟（装模组后才开始计）；`游戏内时间` = 游戏刻（服务器原版统计，含装模组前历史，服务器开着挂机也走）。与"游戏内一天（20 分钟昼夜循环）"无关。所有时间统计已按名称与口径区分，不再混用。
10. **删除当前正在游玩的位置数据**后，本会话的后续保存会重新生成该文件（增量从删除时刻起算），属预期行为。
11. **小窗显示语义**：默认仅在界面打开时（ESC/统计页等）显示；F9 切换"游戏画面常显"；`hideGui`（F1）打开时小窗随之隐藏。打开锦绣装饰等模组的界面时小窗位置已做坐标重置，不会漂移。
12. **置顶默认逻辑**：`profiles.json` 若完全没有 `pins` 字段（旧版索引文件）会自动补"现实游玩时长"置顶；用户清空置顶后字段仍存在，不会被强行补回。

---

## 9. 开发指南

### 9.1 环境与构建

- JDK 21（Zulu 等）；IntelliJ IDEA。
- 本机网络 `maven.neoforged.net` 被污染：**Gradle 发行包用腾讯镜像**（gradle-wrapper.properties）；**NeoForge 仓库重写到 jsdu 镜像** + **local-maven 兜底**（build.gradle 内有完整注释，勿删）。
- 常用命令：
  - `gradlew build`（构建 + 测试）
  - `gradlew test`（单元测试）
  - `gradlew runClient`（开发启动；数据写到 `run/blackannins_statistics`，不污染真实 .minecraft）
  - `gradlew runServer`（服务端零行为验证）

### 9.2 常见修改怎么做

**加一个新的原版统计维度**：原版统计自动覆盖（注册表驱动），无需改代码；若要给某统计特殊格式，改 `UiFormat.custom()`。

**改小窗显示内容/样式**：`client/SessionHud.render()`（行开关读 `BasClientConfig`）+ `lang/zh_cn.json` 的 `gui.bas.session.*`。

**加一个配置项**：`config/BasClientConfig`（BUILDER.define...）→ `lang/*.json` 加 `blackannins_statistics.configuration.<名>` 键 → 使用处 `.get()` 读取（每帧读取安全，NeoForge 动态重载）。

**改统计 UI**：`ui/StatsBrowser`（通用浏览器）与三个 Screen。列表行渲染在 `StatsBrowser.Row`。

**调整保存频率**：配置 `saveIntervalSeconds`，或改 `SessionTracker.captureAndFlush` 的合并逻辑（注意 §10 教训 #2）。

**移植到 Fabric / 新版本**：搬 `stat/`、`storage/`；重写 `ClientStatsBridge`（统计读取路径随版本变化）、`ClientEvents`（事件名/类随版本变化）、`SessionHud`（渲染 API）。参考 §10 各陷阱。

### 9.3 发布前检查

- gradle.properties：`mod_version` 递增；
- `local-maven/` 与镜像重写段（build.gradle）按网络环境取舍；
- jar 大小与构建时间核对（防部署旧包——历史上多次因部署旧包产生"幽灵 bug"）。

---

## 10. 历史 bug 修复记录与教训

1. **`PlayerInteractEvent.getItemStack()` 恒返回空**（1.20.5+ API 变更）——放置采集最初用它判断手持，导致永远不计数。**必须用 `player.getItemInHand(hand)`**。
2. **玩家放置不触发 `EntityPlaceEvent`**（MC 补丁中唯一调用点在末影人）——放置采集改为客户端确认式（意图+确认）。
3. **放置计数"自行增长"**：`captureAndFlush` 用"内存累计值+会话增量"合并，增量从不清空 → 每 60 秒重复叠加一轮。**修复**：改"基线+会话增量"模型（落盘值恒 = 载入基线+会话增量）。**教训**：任何"存量+增量"合并，增量必须在消费后清零或与固定基线合成。
4. **UI 聚合双重计数**：实时数据（live）已含磁盘值，聚合时又加了磁盘文件。**修复**：live 覆盖的档案跳过磁盘读取。
5. **配置页乱码**：mod id 拼写（blackannin**s**_statistics）写错导致翻译键失效。**教训**：mod id 出现在大量键名中，改动需全局搜索核对。
6. **`I18n.get(key)` 无参调用**也会走 `String.format`——lang 值含 `%d` 时抛异常显示 `Format error:`。**教训**：带 `%` 的 lang 值必须用带参 `I18n.get(key, args)`。
7. **原版 TIME 统计的语言覆盖在部分端未生效**——改为**代码级**加"游戏内"前缀（`customStatName` 对 `TIME_STATS` 强制处理），不依赖语言覆盖。
8. **并发修改异常风险**：确认计数（主线程）与异步落盘（IO 线程遍历）并发。**修复**：落盘前深拷贝（`copySnapshot`/`ProfileIndex.copy`）。**教训**：跨线程传递可变对象必须快照。
9. **HUD 每帧遍历注册表**的性能问题。**修复**：增量计算缓存 500ms。
10. **部署旧 jar 产生"幽灵 bug"**：多次因游玩端加载旧构建而误判为新 bug。**教训**：每次交付核对 jar 的字节大小与构建时间。
11. **runClient 缺 LWJGL natives** 会在 `fmlearlywindow` 静默退出——重建依赖清单时不可剔除 natives（本机构建方案见 memory）。
12. **批量补丁脚本中途失败会静默跳过后续段**——多段补丁要么用 Edit 工具逐段执行，要么执行后逐项验证落地（本项目为此建立了落地总检脚本）。
13. **`ModConfigEvent` 是 FML 的 MOD 总线事件**（包 `net.neoforged.fml.event.config`）——游戏总线的监听器永远收不到，且包路径易与 `neoforge.event` 混淆（编译错误的直接原因）。
14. **配置界面的枚举值中文显示**：让枚举实现 NeoForge 的 `TranslatableEnum`（`getTranslatedName()`），界面自动按语言渲染；`Allowed Values` 提示仍为英文枚举名（NeoForge 界面格式，不影响使用）。
15. **旧版 profiles.json 没有 pins 字段**：载入时若字段缺失需补默认置顶；用户主动清空置顶后字段仍存在，不会被重复补回。

---

## 11. 测试清单

见 [TESTPLAN.md](TESTPLAN.md)。核心回归点（每次改动后必测）：

- 单人放置/挖掘 → 数值与原版统计一致 → 退出落盘 → 重进累计；
- FTB Ultimine 连锁挖掘/放置各一轮 → 增量与实际方块数一致；
- **挂机 3 分钟放置数不变**（重复叠加回归测试）；
- 小窗三态（关闭/F9 常显/仅界面）与四角落；
- 配置页修改即时生效（日志出现 `[BAS] 配置已重载`）；
- 管理页删除 → 数据目录与 UI 同步；
- `gradlew runServer` 零行为。

---

## 12. 后续路线

- **M2**：更多 MC 版本适配（核心层零 MC 依赖可直接搬运；重写 `ClientStatsBridge`/`ClientEvents`/HUD 渲染）。
- **M3**：Fabric 版（同上；界面接管改 Fabric 方式）。
- **可选项**：导出 CSV/报告；按时间段的统计（历史曲线）；小窗可编辑显示项排序。

---

*文档版本：2026-11-18 v2（全量审查+优化轮），对应构建 116623 字节 / mod_version 1.0.0。*
