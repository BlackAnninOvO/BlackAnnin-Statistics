# CurseForge 页面文案（可直接复制粘贴）

> 长简介粘贴到 description（Markdown 模式）；短描述粘贴到 summary 字段。

---

## 长简介

```markdown
**中文简介在下方，English description below.**

---

## 中文

这个模组的起因很简单：原版的统计界面只能看当前这一次的数据，换个存档、换个服务器就清零了，而且我一直想要一个能跨客户端累计的统计——所以有了它。

装上之后，你在**每个存档、每个服务器**里的游玩数据都会被分别记录下来，并且汇总到同一个统计中心里。换大版本、换启动器、换电脑上的客户端都没关系，数据会一直接着累计。

**能统计什么**

- 游玩时长、方块破坏与放置、生物击杀与被杀、物品合成/使用/损坏/拾取/丢弃、死亡次数、移动距离等所有原版统计项
- 其他模组加入的方块、物品和生物也会自动出现在统计里（带图标）
- 方块放置没有原版数据，由客户端自行统计（所以只算你自己放的）

**怎么看**

- 统计中心分为全局、单人游戏、多人游戏三页，单人可以按存档逐个查看，多人按服务器逐个查看，也可以看合计
- 多个玩家 ID 的数据分开记录，可以单独查看某个档案，也可以看总和
- 支持搜索、排序，任意条目右键置顶（置顶会跟着数据一起跨端保存）
- "本次游玩"小窗实时显示当前会话的时长和各项计数，离开世界自动清零

**数据在哪、安全吗**

- 全部以明文 JSON 保存在本地 .minecraft 目录里，不联网、不上传，也没有任何遥测
- 想备份就复制文件，想改就手动改，游戏内也有管理页可以删除数据（都有二次确认）
- 放置计数在多人服务器上由客户端统计，服务端不需要安装任何东西

**关于时间**

模组里的时间统计区分了两种口径：游戏内时间（游戏刻，服务器一直开着挂机也会走）和现实时间（真实在线时长）。原版统计保持原样，本模组新增的现实时长则是从装模组之后开始算的。

**其他**

- FTB Ultimine 连锁挖掘/连锁放置的每个方块都会正确计入
- 配置项很全（保存间隔、同步间隔、小窗位置、透明度、逐项开关等），支持中文配置界面
- 服务器不需要装这个模组，装了也没有任何行为

---

## English

The vanilla statistics screen resets between worlds and tells you nothing about your overall playtime — so I made this mod.

Every world and every server you play on gets its own statistics file, all collected into one hub. Switching versions, launchers or client installations doesn't matter: your data keeps accumulating.

**What it tracks**

- Every vanilla stat: play time, blocks broken/placed, mobs killed/killed by, items crafted/used/broken/picked up/dropped, deaths, distances — and blocks, items and entities from other mods are picked up automatically (with icons)
- Block placements aren't in vanilla stats, so this mod counts them itself (only blocks you place)

**How to view**

- The stats hub has Global / Singleplayer / Multiplayer tabs; drill down into individual worlds or servers, or view combined totals
- Data from multiple player IDs is tracked separately — view one profile or everything combined
- Search, sortable columns, and right-click to pin any entry (pins are stored with your data and survive across instances)
- A "this session" HUD shows live time/placed/mined/etc. for your current play session and resets when you leave

**Where is my data**

- Plain JSON files in your local .minecraft folder. No uploads, no telemetry. Back them up by copying, edit them by hand, or delete data in-game (with confirmation dialogs)
- Works on multiplayer servers without installing anything server-side

**About time stats**

In-game time (measured in game ticks, from server-side vanilla stats) and real time (wall clock, counted since you installed the mod) are shown separately on purpose.

**Other notes**

- Every block from FTB Ultimine chain mining/placing is counted correctly
- Tons of config options (save interval, sync interval, HUD corner, opacity, per-line toggles), with a localized config screen
```

---

## 简洁描述（summary 字段）

```
统计你在每个存档和服务器的一切数据，换版本、换客户端也能接着累计；纯客户端，服务端免装，数据只存在本地。| Per-world & per-server stats that survive version and client switches. Client-side only, stored 100% locally.
```
