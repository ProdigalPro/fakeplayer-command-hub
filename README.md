<p align="center">
  <img src="src/main/resources/assets/fakeplayer-manager/icon.png" alt="假人综合管理中枢 / FakePlayer Command Hub" width="144" height="144" />
</p>

<h1 align="center">假人综合管理中枢 · FakePlayer Command Hub</h1>

<p align="center">
  <b>面向 Minecraft 26.2 (Fabric) 的全能型 Carpet 假人可视化管理中枢与开放扩展平台</b><br/>
  <b>All-in-One Visual Fake-Player Command Hub &amp; Extensible Platform for Minecraft 26.2 (Fabric)</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-26.2-3FC68F?style=flat-square" alt="Minecraft 26.2" />
  <img src="https://img.shields.io/badge/Loader-Fabric-5BA8FF?style=flat-square" alt="Fabric" />
  <img src="https://img.shields.io/badge/Java-25-F0B954?style=flat-square" alt="Java 25" />
  <img src="https://img.shields.io/badge/Extension%20API-v1-B48CF2?style=flat-square" alt="API v1" />
  <img src="https://img.shields.io/badge/License-MIT--NC-EE6B73?style=flat-square" alt="MIT-NC License" />
</p>

<p align="center">
  <a href="#中文介绍">简体中文</a> ·
  <a href="#english-documentation">English</a> ·
  <a href="docs/API.md">开放扩展接口文档 / Extension API Docs</a> ·
  <a href="LICENSE">MIT-NC 协议 / License</a>
</p>

---

<a id="中文介绍"></a>

## 简体中文介绍

**假人综合管理中枢（FakePlayer Command Hub，Mod ID：`fakeplayer-manager`）** 是一款专为 Minecraft `26.2` Fabric 与 Carpet 生态打造的高颜值、高实用性假人可视化管理模组。  
无需反复记忆冗长的 `/player` 指令，通过一个快捷键（默认 **`F7`**）即可完成**假人建档、拖拽派遣/召回、3D 模型与动作预览、中文快捷指令、在线与休眠离线背包/末影箱管理、Tab 列表生命与饱食监控、聊天刷屏静默**等全流程操作，并内置**开放扩展接口（API v1）**，方便第三方假人/机器人模组无缝接入。

### 核心功能详解

#### 1. 共享档案库与直观拖拽交互
- **双栏实时同步**：左侧「在场」与中间「已存档」双栏实时同步，假人派遣/召回/状态变更即时刷新，无需反复开关界面。
- **拖拽即操作**：
  - 从「已存档」拖入「在场」→ **立即派遣假人**；
  - 从「在场」拖入「已存档」→ **立即召回假人**；
  - 在「已存档」栏内上下拖动 → **自由调整假人排序**并持久化保存。
- **新增假人一步到位**：点击 `+ 新增假人` 自动填充当前位置、朝向与顺延编号（默认显示 `假人_1`、`假人_2`…），支持「仅保存档案」或「新增并派遣」，配置完直接召唤。
- **清晰的档案双向同步**：
  - **按档案归位（档案 → 假人）**：将在场假人重置回档案记录的坐标与预设动作；
  - **以当前位置覆盖档案（假人 → 档案）**：将假人当前的新位置/状态写回档案，支持「完整覆盖 / 仅覆盖档案 / 另存为新档案」。
- **跨维度一键传送**：支持 **`传送到假人身边`**（在场假人）与 **`传送到档案位置`**（休眠假人），以及 **`传送假人到我身边`**。

#### 2. 精简控制面板与 3D 交互预览
- **全皮肤 3D 假人预览**：完整支持在线与休眠/离线假人的皮肤缓存渲染（含帽子、外套等外层皮肤）；默认静止不随鼠标乱晃，**鼠标按住可 360° 拖动旋转，双击回正**。
- **姿势预览按钮**：预览框右下角内置 **`潜 / 走 / 跑`** 动作预览切换，直观查看假人外观与姿态。
- **精简高频操作行**：控制面板聚焦 **`[编辑] [背包] [前往] [删除]`**，去掉与卡片/拖拽重复的冗余按钮。
- **底部批量操作与审计日志**：一键 `全部派遣 / 全部召回 / 全部中止`，控制面板右下角实时记录最近操作审计。

#### 3. 无限可扩展纯中文快捷指令系统
- **纯中文界面 + 完整指令悬停提示**：按钮正面不暴露英文命令，鼠标悬停即显示完整执行的指令与中文作用说明，点击后**立即执行**（主界面单人模式默认不暂停游戏）。
- **自由增删改与色标分组**：支持无限数量快捷指令，右键任意指令可编辑、自定义按钮色标、调整单次/持续/定时循环（精确到刻与秒）或删除，也支持自定义服务端指令（支持 `{name}`、`{executor}` 占位符）。
- **窄屏自适应向下滚动**：页面宽度变窄时快捷指令网格自动在 4 列 / 3 列 / 2 列间切换，并支持滚轮平滑向下滚动。

#### 4. 在线与休眠离线假人背包 & 末影箱管理
- **GCA 风格上下对齐 1:1 背包**：假人装备栏（4 护甲 + 副手）、27 格主背包、9 格快捷栏 + `1~9` 实时主手切换条，与玩家自身背包严格垂直对齐，支持 `Shift+点击` 智能转移。
- **休眠假人离线背包编辑**：假人召回后依然可直接打开并修改其装备、背包与末影箱，关闭自动写入玩家存档，下次派遣立即生效。
- **悬浮末影箱抽屉（可调位置 + 真正默认展开）**：
  - 支持将「假人末影箱」与「我的末影箱」停靠在 **`右侧悬浮`** 或 **`左侧 · 快捷指令下方`**，在背包底栏可点击 **`⇄ 换边`** 一键实时切换；
  - 设置中开启「默认展开」后由服务端同步初始化，打开背包第 1 帧即保持展开状态，彻底杜绝闪烁与合拢。
- **生态兼容与防冲突**：精准识别并兼容 **Carpet Org Addition**、**GCA**、**QuickShulker**（绝不误拦截潜影盒或工作台），全面上报悬浮抽屉区域给 **JEI** 避免遮挡。

#### 5. Tab 状态监控、权限控制、静默与个性化 UI
- **Tab 列表增强**：在 Tab 玩家列表将假人显示为中文备注名，并实时显示彩色 **`❤生命 饱饱食`**（可独立开关）。
- **精细化权限同步**：适配 OP、单人创造作弊与 Carpet `commandPlayer` 规则；「允许创造模式假人 / 允许 OP 假人」全局开关严格校验 **OP 4 级管理员权限**，取消 OP 后实时同步回收。
- **聊天消息静默与 7 天归档**：分类型折叠假人进出世界、背包打开与操作刷屏，自动保存 7 天记录并支持搜索与一键复制。
- **高度可定制的清晰扁平 UI**：
  - 8 套高质感纯色主题 + `config/fakeplayer-manager/themes/*.json` 自定义配色扩展；
  - 窗口缩放（75%–130%）、窄/标准/宽 3 档宽度实时调节、**极简双栏模式**（隐藏控制面板并在右侧完整展示 JEI）；
  - 每个功能模块均可独立开关，全页面支持 **`E` / `Esc`** 快捷关闭，并智能区分「从主页打开返回主页」与「世界右键打开返回世界」；
  - 高像素史蒂夫全息指挥徽标（Mod Menu 512×512 高清图标 + UI 内部 8 帧眨眼动态图标）。

#### 6. 开放扩展端口（API v1）
模组对外开放了稳定的 `com.fakeplayermanager.api` 扩展端口与 Fabric Entrypoint（`"fakeplayer-manager"`），任何第三方假人/机器人/自动化模组无需 Mixin 即可接入：
- **`FakePlayerBackend`**：接入自定义假人引擎（识别、权限校验、派遣、召回、停止与命令分发，内置 Carpet 后端优先级 `0`）；
- **`HubActionProvider`**：向管理中枢注册自定义快捷动作与服务端处理器；
- **`HubEventListener`**：监听假人派遣、召回、档案保存/删除、背包打开、快捷指令执行等生命周期事件。

> 详细接入指南与完整代码示例请查阅 **[docs/API.md](docs/API.md)**。

### 环境要求与构建

| 项目 | 要求 |
| :--- | :--- |
| Minecraft | `26.2` |
| Fabric Loader | `>= 0.19.3` |
| Fabric API | `>= 0.158.0+26.2` |
| Java | `JDK 25` |
| 推荐搭配 | `Carpet Mod`、`JEI`、`Mod Menu` |

```bash
# 克隆并构建
git clone https://github.com/sunxunshuai/fakeplayer-command-hub.git
cd fakeplayer-command-hub
./gradlew clean build
# 构建产物位于 build/libs/fakeplayer-manager-26.2-<version>.jar
```

---

<a id="english-documentation"></a>

## English Documentation

**FakePlayer Command Hub** (`fakeplayer-manager`) is a comprehensive, visual fake-player management hub and open extension platform for **Minecraft 26.2 (Fabric)** and the **Carpet** ecosystem.  
Press a single hotkey (default **`F7`**) to manage shared server-side fake-player profiles, drag-and-drop summon/recall/reorder bots, inspect 3D skin previews with pose animations, run unlimited customizable quick actions, manage both live and offline (recalled) inventories & Ender Chests, monitor live vitals on the Tab list, silence chat spam, and plug in external bot mods through **Extension API v1**.

### Key Features

1. **Shared Server Profiles & Drag-and-Drop Workflow**
   - Live real-time sync between **Online** and **Saved** lists without reopening the GUI.
   - Drag Saved → Online to **summon**, Online → Saved to **recall**, and drag Saved cards vertically to **reorder**.
   - One-click **Add & Summon**, explicit directional syncing (**Restore to Profile `[Profile → Bot]`** vs **Overwrite Profile `[Bot → Profile]`**), and **cross-dimension Teleport to Bot / Profile**.
2. **Streamlined Control Panel & Interactive 3D Preview**
   - Full outer-layer skin caching for both online and dormant/recalled fake players.
   - Stationary by default; **drag to rotate 360°**, **double-click to reset**, and preview **Sneak / Walk / Run** animations.
   - Focused `[Edit] [Inventory] [Teleport] [Delete]` action row, batch footer (`Summon All / Recall All / Stop All`), and live audit log.
3. **Unlimited Customizable Quick Actions**
   - Full hover tooltips showing the exact command and description; executes immediately without pausing singleplayer.
   - Unlimited entries with right-click edit/delete, accent color tags, once/continuous/interval modes, custom commands (`{name}`, `{executor}`), and responsive 4/3/2-column vertical scrolling on narrow screens.
4. **Live & Offline Fake-Player Inventory + Ender Chest Drawers**
   - Native 1:1 GCA-aligned dual-inventory layout with armor, offhand, 1–9 active hotbar strip, and `Shift+Click` smart transfer.
   - **Offline Inventory Editing**: directly edit equipment, inventory, and Ender Chest of recalled/dormant fake players (saved directly to playerdata).
   - **Configurable Floating Ender Chests**: dock on the **Right** or **Left below Quick Actions** with a live **`⇄ Swap Side`** footer button, plus server-synchronized **Default-Open** state from frame 0.
   - Precision compatibility with **Carpet Org Addition**, **GCA**, **QuickShulker** (never hijacks shulker boxes), and **JEI** exclusion zones.
5. **Tab Vitals, Permission Guard, Chat Silencer & Customizable Flat UI**
   - Live colored **`❤HP` & `Food`** indicators + custom display names in the Tab overlay (individually toggleable).
   - Strict **OP Level 4** guard for server-wide Creative/OP bot switches with real-time revocation sync.
   - Categorized chat silencer with 7-day searchable/copyable log.
   - 8 curated sharp-corner flat themes + custom JSON themes (`config/fakeplayer-manager/themes/*.json`), live UI scale & width presets, **Minimalist 2-Column Mode** (keeps JEI fully visible), per-module toggles, `E`/`Esc` close, and a high-pixel Steve Command Hub emblem (512×512 Mod Menu icon + 8-frame live animated in-GUI emblem).
6. **Open Extension Port (API v1)**
   - Built-in public API (`com.fakeplayermanager.api`) and Fabric entrypoint (`"fakeplayer-manager"`) enabling third-party fake-player/bot mods to plug in custom backends (`FakePlayerBackend`), custom quick actions (`HubActionProvider`), and lifecycle listeners (`HubEventListener`) without mixins.
   - See **[docs/API.md](docs/API.md)** for full integration instructions and examples.

### Building from Source

- **Requirements**: JDK 25, Fabric Loader `>= 0.19.3`, Minecraft `26.2`.
- Run `./gradlew clean build` (or `.\gradlew.bat clean build` on Windows). Output JAR is written to `build/libs/`.

---

## 协议 / License

本项目采用 **[MIT-NC (MIT Non-Commercial License)](LICENSE)** 协议开源：
- 允许免费用于学习、个人游玩、非商业社区服务器、二次开发与分发（须保留版权与协议声明）；
- **未经作者书面授权，禁止任何形式的商业用途**（包括但不限于付费售卖、收费整合包捆绑、付费下载站分发或商业盈利服务器使用）。

This project is licensed under the **[MIT Non-Commercial License (MIT-NC)](LICENSE)**. Free for non-commercial use, modification, and redistribution with attribution; commercial use requires prior written consent from the copyright holder.
