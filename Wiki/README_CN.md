# GuildPlugin

功能完整的 Minecraft 公会/阵营系统插件，支持 Spigot、Paper、Purpur 和 Folia。

> **方便的话请开启匿名遥测。** bStats 只上报服务端软件、版本和在线人数，不会上传玩家名或聊天。升级到 1.6.8 后，请按下方「运营方能力与对外集成」三步自愿开启。

## 1.6.8 更新补充

- PlaceholderAPI、权限检查和公会查询不再在游戏线程等待数据库，修复 #42 / #43 的看门狗卡住
- 首次加载成员关系时不再阻塞进服后的聊天、家、仓库、GUI 和领地操作，数据未就绪时提示 `general.data-loading`
- 公会列表在 Vault 货币名为空时不再 NPE（#44）
- Guild API 仍为 `1.6.7`，声明 `guild-api.min: 1.6.3` 的模块可继续加载
- 遥测仍为自愿开启。升级后如政策允许，请打开开关并让 OP 选择允许，便于按真实 Paper / Folia 环境做兼容

## 环境要求

- Minecraft 1.20.1+（Spigot / Paper / Purpur）
- Java 17+
- Vault（可选，用于经济系统）
- PlaceholderAPI（可选）

### 服务端兼容

| 软件 | 版本 |
|:----:|:----:|
| Spigot / Paper / Purpur | 1.20.1+ |
| Folia | 核心可运行；`/guildworld` 仅白名单版本（**不含 1.20.1**，见 `ServerUtils.FOLIA_SUPPORTED_VERSIONS`） |
| 混合核心（仅 Bukkit API） | **官方支持目标**；编译期仅依赖 `spigot-api` |

详细功能矩阵、CI 门禁与开发者约束见 **[平台兼容矩阵](./Platform-Compatibility_CN.md)**。

## 安装

1. 从 [GitHub Releases](https://github.com/chenasyd/-GuildPlugin/releases) 下载最新版本
2. 将 `guild-plugin-{version}.jar` 放入服务器 `plugins/` 目录
3. 重启服务器，配置文件将自动生成
4. 根据需要编辑 `plugins/GuildPlugin/config.yml` 和语言文件
5. 执行 `/guildadmin reload` 应用更改（运行时配置 + 语言；**不会**重连数据库 / Bungee）

## 功能

### 公会管理
创建、解散公会，邀请、踢出、提升、降级成员。基于角色的权限系统（会长、官员、成员）。公会传送点系统和入会申请系统。

### 经济系统
公会资金管理，支持存款、取款和转账。Vault 集成。等级升级费用可通过 `config.yml` 配置。

### 关系系统
公会间支持中立、同盟、敌对、战争、停战关系。关系请求附带接受/拒绝流程，自动过期机制。

### 等级系统
公会等级提升解锁更多成员上限。等级和升级花费完全可配置。

### GUI 界面
所有公会操作均有图形化界面。基于槽位的按钮检测机制确保跨语言兼容。

### 多语言
内置 **26** 种语言包（`lang/core/` + `lang/gui/`）：`en`、`zh`、`pl`、`br`、`de`、`fr`、`ru`、`zh_tw`、`ms`、`ja`、`ko`、`es`、`pt`、`it`、`nl`、`sv`、`tr`、`vi`、`th`、`cs`、`uk`、`ro`、`hu`、`da`、`fi`、`no`。

### 模块化 SDK
支持外部模块开发，完整的 API 覆盖（6 个示例模块）。运行时热加载/卸载/重载模块。模块卸载时自动清理监听器、定时任务、命令、GUI 和占位符注册。Folia 兼容性守卫（`folia-compatible` 声明）和 ClassLoader 泄漏检测。

### 多世界与公会战
虚空世界 CRUD、选区导出自研 `.gws` 预设、锚点 A/B/观众。固定地图公会战：发起→报名→进场倒计时→积分/限时/存活胜负→战后销毁实例。详见 [GuildWorld](./GuildWorld.md)、[GuildWar](./GuildWar.md)。跨服战场仅为 **跨服代理协议骨架**，**未接线生产开战**（见 [CrossServer-War](./CrossServer-War.md)）。

### 模块 GUI 增强
模块 GUI 支持图片模式（ImagoCore 绑定）、基岩版表单（Cumulus 表单提供者）以及服务器管理员通过 `gui-config.yml` 自定义物品/文本/标志。

## 命令

### 玩家命令 (`/guild`)

| 命令 | 权限 | 说明 |
|:----:|:----:|:----:|
| `/guild` | `guild.use` | 打开主 GUI 界面 |
| `/guild create <名称> [标签] [描述]` | `guild.create` | 创建公会 |
| `/guild info` | `guild.use` | 查看公会信息 |
| `/guild members` | `guild.use` | 成员列表 |
| `/guild invite <玩家>` | `guild.invite` | 邀请玩家 |
| `/guild kick <玩家>` | `guild.kick` | 踢出成员 |
| `/guild promote <玩家>` | `guild.promote` | 提升成员为官员 |
| `/guild demote <玩家>` | `guild.demote` | 降级官员为成员 |
| `/guild accept <公会名>` | `guild.use` | 接受公会邀请 |
| `/guild decline <公会名>` | `guild.use` | 拒绝公会邀请 |
| `/guild leave` | `guild.use` | 离开公会 |
| `/guild delete` | `guild.delete` | 删除公会（打开确认 GUI） |
| `/guild delete confirm` | `guild.delete` | 确认删除公会 |
| `/guild delete cancel` | `guild.delete` | 取消删除公会 |
| `/guild sethome` | `guild.sethome` | 设置公会传送点 |
| `/guild home` | `guild.home` | 传送到公会传送点 |
| `/guild deposit <金额>` | `guild.deposit` | 存入资金 |
| `/guild withdraw <金额>` | `guild.withdraw` | 提取资金 |
| `/guild transfer <玩家> <金额>` | `guild.transfer` | 转账给其他玩家 |
| `/guild logs` | `guild.use` | 查看公会操作日志 |
| `/guild placeholder <player\|guild\|rank>` | `guild.use` | 获取占位符信息 |
| `/guild time` | `guild.use` | 查看公会创建时长 |
| `/guild telemetry <accept\|decline\|reset>` | op | 允许、拒绝或重置本服匿名 bStats |
| `/guild help` | `guild.use` | 显示帮助信息 |

#### `/guild relation` 关系子命令

| 命令 | 权限 | 说明 |
|:----:|:----:|:----:|
| `/guild relation list` | `guild.relation` | 列出所有关系 |
| `/guild relation create <公会> [类型]` | `guild.relation` | 创建关系（默认同盟） |
| `/guild relation accept <公会>` | `guild.relation` | 接受关系请求 |
| `/guild relation reject <公会>` | `guild.relation` | 拒绝关系请求 |
| `/guild relation delete <公会>` | `guild.relation` | 删除关系 |

关系类型：`neutral`（中立）、`ally`（同盟）、`enemy`（敌对）、`war`（战争）、`truce`（停战）

#### `/guild economy` 经济子命令

| 命令 | 权限 | 说明 |
|:----:|:----:|:----:|
| `/guild economy info` | `guild.economy` | 查看经济信息 |
| `/guild economy deposit <金额>` | `guild.economy` | 存入资金（同上） |
| `/guild economy withdraw <金额>` | `guild.economy` | 提取资金（同上） |
| `/guild economy transfer <公会> <金额>` | `guild.economy` | 向其他公会转账 |

### 管理员命令 (`/guildadmin`)

| 命令 | 权限 | 说明 |
|:----:|:----:|:----:|
| `/guildadmin` | `guild.admin` | 管理员主菜单 |
| `/guildadmin reload` | `guild.admin` | 重载运行时配置与语言（不重连 DB/Bungee） |
| `/guildadmin list` | `guild.admin` | 列出所有公会 |
| `/guildadmin info <公会>` | `guild.admin` | 查看公会详情 |
| `/guildadmin delete <公会>` | `guild.admin` | 强制删除公会 |
| `/guildadmin freeze <公会>` | `guild.admin` | 冻结公会 |
| `/guildadmin unfreeze <公会>` | `guild.admin` | 解冻公会 |
| `/guildadmin transfer <公会> <新会长>` | `guild.admin` | 转让会长 |
| `/guildadmin economy <公会> <set\|add\|remove> <金额>` | `guild.admin` | 管理公会经济 |
| `/guildadmin update` | `guild.admin` | 检查更新 |
| `/guildadmin update download` | `guild.admin.update` | 显示手动下载链接（不会自动下载） |
| `/guildadmin test <gui\|economy\|relation>` | `guild.admin` | 运行测试（GUI/经济/关系） |
| `/guildadmin help` | `guild.admin` | 显示帮助信息 |

#### `/guildadmin relation` 关系管理

| 命令 | 权限 | 说明 |
|:----:|:----:|:----:|
| `/guildadmin relation gui` | `guild.admin` | 打开关系管理 GUI |
| `/guildadmin relation list` | `guild.admin` | 列出所有关系 |
| `/guildadmin relation create <公会1> <公会2> <类型>` | `guild.admin` | 创建关系 |
| `/guildadmin relation delete <公会1> <公会2>` | `guild.admin` | 删除关系 |

### 模块管理命令 (`/guildmodule`)

| 命令 | 权限 | 说明 |
|:----:|:----:|:----:|
| `/guildmodule list` | `guild.admin.module` | 列出已加载模块 |
| `/guildmodule load <文件.jar>` | `guild.admin.module` | 加载模块 |
| `/guildmodule unload <模块ID>` | `guild.admin.module` | 卸载模块 |
| `/guildmodule reload <模块ID>` | `guild.admin.module` | 重载模块 |
| `/guildmodule info <模块ID>` | `guild.admin.module` | 查看模块详情 |
| `/guildmodule cloud` | `guild.admin.module` | 列出云端可用模块 |
| `/guildmodule cloud download <模块ID>` | `guild.admin.module` | 显示模块下载链接（仅手动下载） |

### 世界管理 (`/guildworld`)

权限：`guild.admin.world`。别名：`gworld` / `公会世界`。  
完整说明：[GuildWorld.md](./GuildWorld.md)。

| 命令 | 说明 |
|:----:|:----:|
| `/guildworld create\|list\|info\|load\|unload\|delete` | 虚空世界生命周期 |
| `/guildworld tp <世界>` | 安全传送 |
| `/guildworld edit …` | 编辑模式、选区、锚点、导出预设 |
| `/guildworld preset …` | 预设列表/粘贴/删除/绑定 |
| `/guildworld restore …` | 崩溃残留恢复 |

### 公会战 (`/guildwar`)

权限：`guild.war`（`guild.war.admin` 强制结束）。别名：`gwar` / `公会战`。  
完整说明：[GuildWar.md](./GuildWar.md)。

| 命令 | 说明 |
|:----:|:----:|
| `/guildwar challenge <公会> [选项]` | 发起（官员） |
| `/guildwar accept\|deny` | 接受/拒绝 |
| `/guildwar join\|leave\|ready` | 报名 / 提前开局 |
| `/guildwar cancel\|status` | 取消 / 状态 |
| `/guildwar admin end <id>` | 强制结束 |

别名：`/g` 对应 `/guild`，`/ga` 对应 `/guildadmin`。

### 全部权限节点

| 权限节点 | 默认值 | 说明 |
|:--------:|:------:|:----:|
| `guild.use` | true | 使用公会系统 |
| `guild.create` | true | 创建公会 |
| `guild.invite` | true | 邀请玩家 |
| `guild.kick` | true | 踢出成员 |
| `guild.promote` | true | 提升成员 |
| `guild.demote` | true | 降级成员 |
| `guild.delete` | op | 删除公会 |
| `guild.sethome` | true | 设置公会传送点 |
| `guild.home` | true | 传送至公会传送点 |
| `guild.relation` | true | 管理公会关系 |
| `guild.economy` | true | 管理公会经济 |
| `guild.deposit` | true | 存入资金 |
| `guild.withdraw` | true | 提取资金 |
| `guild.transfer` | true | 转账 |
| `guild.admin` | op | 管理员权限 |
| `guild.admin.module` | op | 模块管理 |
| `guild.admin.update` | op | 下载安装更新 |
| `guild.admin.world` | op | 多世界 / 预设管理 |
| `guild.war` | true | 公会战 |
| `guild.war.admin` | op | 强制结束公会战 |

## 配置

### config.yml（节选）

```yaml
database:
  type: sqlite     # sqlite 或 mysql
  mysql:
    host: localhost
    port: 3306
    database: guild
    username: root
    password: ""
    pool-size: 10

guild:
  min-name-length: 3
  max-name-length: 20
  max-tag-length: 6
  max-description-length: 100
  max-members: 50
  creation-cost: 1000.0
  max-level: 10
  levels:
    1: 5000.0
    2: 10000.0
    3: 20000.0
    4: 35000.0
    5: 50000.0
    6: 75000.0
    7: 100000.0
    8: 150000.0
    9: 200000.0

permissions:
  default:
    can-create: true
    can-invite: true
    can-kick: true
    can-promote: true
    can-demote: false
    can-delete: false
```

等级花费由配置驱动，编辑后执行 `/guildadmin reload` 即可应用。

## 等级与成员上限

| 等级 | 升级花费 | 最大成员数 |
|:---:|-------:|:--------:|
| 1 | 0 | 6 |
| 2 | 5,000 | 12 |
| 3 | 10,000 | 18 |
| 4 | 20,000 | 24 |
| 5 | 35,000 | 30 |
| 6 | 50,000 | 40 |
| 7 | 75,000 | 50 |
| 8 | 100,000 | 60 |
| 9 | 150,000 | 80 |
| 10 | 200,000 | 100 |

等级和花费可在 `config.yml` 中自由配置。

## PlaceholderAPI 变量

详细变量列表请参阅 [PlaceholderAPI 参考文档](PLACEHOLDER_API.md)。

## 数据库

插件通过 HikariCP 连接池支持 SQLite 和 MySQL。

### 数据表一览

| 表名 | 用途 |
|:----:|:----:|
| `guilds` | 公会主信息（名称、标签、描述、会长、传送点等） |
| `guild_members` | 公会成员（UUID、角色、加入时间） |
| `guild_applications` | 入会申请记录 |
| `guild_invites` | 邀请记录（含过期时间） |
| `guild_relations` | 公会关系（同盟/敌对/战争/停战） |
| `guild_economy` | 公会经济（余额、等级、经验值、成员上限） |
| `guild_contributions` | 成员贡献记录 |
| `guild_logs` | 操作日志 |
| `guild_currencies` | 虚拟货币（A/B/C 币，按成员+公会维度） |
| `guild_member_investments` | 成员投资追踪（累计存取款） |

## 从源码构建

要求：Java 17+，Maven 3.6+

```bash
git clone https://github.com/chenasyd/-GuildPlugin.git
cd GuildPlugin
mvn clean package -pl guild-plugin
```

输出：`guild-plugin/target/guild-plugin-{version}.jar`

包含示例模块构建：

```bash
mvn clean package -pl guild-plugin -Pbuild-announcement-module
```

## 模块 SDK

模块开发文档请参阅 [SDK 开发者指南](SDK%20Developer-Guide.md)。

模块支持运行时热加载/卸载/重载。卸载时框架会自动清理所有注册项（监听器、定时任务、命令、GUI、占位符、EventBus 订阅）。`module.yml` 中的 `folia-compatible` 标志用于 Folia 兼容门控；重载时会检测 ClassLoader 泄漏并提示陈旧引用。

### 模块 GUI 增强

模块 GUI 支持图像模式（ImagoCore 绑定）、基岩版表单（Cumulus 提供方），以及服主通过 `gui-config.yml` 自定义物品/文本/标志。

## 运营方能力与对外集成（config.yml）

| 配置段 | 说明 |
|--------|------|
| `operator-capabilities.enabled` | **默认 `false`**。总开关：关闭时禁用 `/guildadmin update`、`/guildmodule cloud`、自动 `update-check` 联网与遥测询问。设为 `true` 并重载后，控制台会打印**责任边界声明**（服主自行承担合规与第三方条款义务）。 |
| `telemetry.enabled` | 在总开关为 `true` 时生效；OP 进服 bStats **同意**提示；仅「允许」后上报。`/guild telemetry accept\|decline\|reset`。 |
| `update-check.*` | 在总开关为 `true` 时生效；启动/周期 GitHub + Modrinth 检查。二开版本可配合 `skip-automatic-for-forks`；手动检查见 `/guildadmin update`（亦需总开关）。 |

### 请自愿开启遥测

公开统计页：[Guild Plugin on bStats](https://bstats.org/plugin/bukkit/Guild%20Plugin/31803)。开启后我们能看到真实在用的 Paper / Folia / Leaf 版本，兼容性修复可以跟着实际服务器走。

会上报：服务端软件、Minecraft 版本、插件版本、在线人数、Java/系统概况、服务器大致地区。  
不会上报：玩家名、UUID、聊天、公会名、玩家 IP。

两项开关默认都是 `false`。只有 OP 选择允许后才会上传。

1. 编辑 `plugins/GuildPlugin/config.yml`：

```yaml
operator-capabilities:
  enabled: true
telemetry:
  enabled: true
  bstats-plugin-id: 31803
```

2. 执行 `/guildadmin reload`，并阅读控制台责任声明。
3. 用 OP 进服，点击 **允许**，或执行 `/guild telemetry accept`。

之后可用 `/guild telemetry decline` 关闭，或把任一开关改回 `false`。

## 版本号命名规则

GuildPlugin 使用以下版本号命名规则：

| 类型 | 格式 | 示例 | 说明 |
|:----:|:----:|:----:|:----:|
| 正式版本 | `x.x.x` | `1.6.5` | 稳定发布版 |
| 预发布版本 | `x.x.x-snapshot.N` | `1.6.7-snapshot.2` | 开发快照版，N 为快照序号 |
| 三方二开版本 | `x.x.x-forkname.N` | `1.6.4-elaria.1` | 非官方维护的修改版 |

`v` 前缀（如 `v1.6.5`）为可选，插件自动识别 — `1.6.5` 和 `v1.6.5` 等价。

**二次开发须知**：如果你 fork 并修改了本插件，必须修改版本号后缀以标识你的分支。格式为 `x.x.x-你的标识.N`，其中 `你的标识` 为小写字母的 fork 名称，`N` 为你的迭代序号。例如从 `1.6.4` fork 后项目名为 "elaria"，则使用 `1.6.4-elaria.1`。这确保更新检查器能区分你的版本与官方版本，并向用户发出相应提示。

更新检查器同时访问 GitHub 和 Modrinth 两个源。若本地版本号不符合官方格式（`x.x.x` 或 `x.x.x-snapshot.N`），且 `update-check.skip-automatic-for-forks` 为 `true`（默认），将跳过自动远程检查并提示当前可能为三方二开版本；服主仍可通过 `/guildadmin update` 手动核对版本。

## 链接

- GitHub：[chenasyd/-GuildPlugin](https://github.com/chenasyd/-GuildPlugin)
- Issues：[提交问题](https://github.com/chenasyd/-GuildPlugin/issues)
- Wiki：[文档](https://github.com/chenasyd/-GuildPlugin/wiki)

## 许可证

GNU GPL v3.0
