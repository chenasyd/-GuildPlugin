# GuildPlugin — Quick Start

A feature-complete Minecraft guild/faction system. Supports Spigot, Paper, Purpur, and Folia.

> **Please enable anonymous telemetry if you can.** bStats only reports server software, versions, and player counts. Player names and chat are never sent. After upgrading to 1.6.8, follow the three-step opt-in under Operator capabilities.

## What's new in 1.6.8

- PlaceholderAPI, permission checks, and guild lookups no longer wait on JDBC on the game thread, fixing the watchdog freeze in #42 / #43
- First membership load no longer blocks chat, home, warehouse, GUI, or territory actions; players see `general.data-loading` until data is ready
- Guild list no longer throws NPE when Vault returns a null currency name (#44)
- Guild API stays `1.6.7`; modules with `guild-api.min: 1.6.3` continue to load
- Anonymous telemetry stays opt-in. After upgrading, please consider enabling it so compatibility work can follow real Paper / Folia servers

## Requirements

- Minecraft 1.20.1+
- Java 17+
- Vault (optional, for economy)
- PlaceholderAPI (optional)

### Server Compatibility

| Software | Version |
|:--------:|:-------:|
| Spigot | 1.20.1+ |
| Paper | 1.20.1+ |
| Purpur | 1.20.1+ |
| Folia | Core OK; `/guildworld` only on whitelist (not 1.20.1) |
| Hybrid cores (Bukkit API only) | **Supported target**; compile-time `spigot-api` only |

See **[Platform Compatibility Matrix](./Platform-Compatibility_EN.md)** for feature matrix, CI gates, and developer rules.

## Installation

1. Download from [Releases](https://github.com/chenasyd/-GuildPlugin/releases)
2. Place the JAR in `plugins/`
3. Restart the server
4. Configure `plugins/GuildPlugin/config.yml`
5. Run `/guildadmin reload` (runtime configs + languages; does not reconnect DB/Bungee)

## Features

### Guild Management
Create and disband guilds; invite, kick, promote, and demote members. Role-based permission system (leader, officer, member). Guild home teleport system and join application system.

### Economy System
Guild fund management with deposit, withdrawal, and transfer. Vault integration. Level-up costs configurable via `config.yml`.

### Relation System
Guild relations: neutral, ally, enemy, war, truce. Relation requests with accept/decline flow and automatic expiration.

### Level System
Guild leveling unlocks higher member caps. Levels and upgrade costs fully configurable.

### GUI Interface
All guild operations feature a graphical interface. Slot-based button detection ensures cross-language compatibility.

### Multi-language
**26** bundled languages (`lang/core/` + `lang/gui/`): `en`, `zh`, `pl`, `br`, `de`, `fr`, `ru`, `zh_tw`, `ms`, `ja`, `ko`, `es`, `pt`, `it`, `nl`, `sv`, `tr`, `vi`, `th`, `cs`, `uk`, `ro`, `hu`, `da`, `fi`, `no`.

### Modular SDK
External module development with full API coverage (6 example modules). Hot load/unload/reload of modules at runtime. Automatic cleanup of listeners, tasks, commands, GUIs, and placeholder registrations on module unload. Folia compatibility guard (`folia-compatible` declaration) and ClassLoader leak detection.

### Worlds & Guild War
Void-world CRUD, wand selection, self-made `.gws` presets with A/B/spectator anchors. Fixed-map guild war: challenge → signup → arena countdown → score/timed/survive → destroy instance. See [GuildWorld](./GuildWorld_EN.md), [GuildWar](./GuildWar_EN.md). Cross-server war is a **proxy protocol skeleton only** (not production-wired — see [CrossServer-War](./CrossServer-War.md)).

### Module GUI Enhancement
Module GUIs support image mode (ImagoCore binding), Bedrock Edition forms (Cumulus form provider), and server admin customization of items/text/flags via `gui-config.yml`.

## Commands

### Player Commands (`/guild`)

| Command | Permission | Description |
|:-------:|:----------:|:-----------:|
| `/guild` | `guild.use` | Open main GUI |
| `/guild create <name> [tag] [desc]` | `guild.create` | Create a guild |
| `/guild info` | `guild.use` | View guild info |
| `/guild members` | `guild.use` | List members |
| `/guild invite <player>` | `guild.invite` | Invite a player |
| `/guild kick <player>` | `guild.kick` | Kick a member |
| `/guild promote <player>` | `guild.promote` | Promote to officer |
| `/guild demote <player>` | `guild.demote` | Demote officer |
| `/guild accept <guild>` | `guild.use` | Accept invitation |
| `/guild decline <guild>` | `guild.use` | Decline invitation |
| `/guild leave` | `guild.use` | Leave guild |
| `/guild delete` | `guild.delete` | Delete guild (opens confirm GUI) |
| `/guild delete confirm` | `guild.delete` | Confirm deletion |
| `/guild delete cancel` | `guild.delete` | Cancel deletion |
| `/guild sethome` | `guild.sethome` | Set guild home |
| `/guild home` | `guild.home` | Teleport to guild home |
| `/guild deposit <amount>` | `guild.deposit` | Deposit funds |
| `/guild withdraw <amount>` | `guild.withdraw` | Withdraw funds |
| `/guild transfer <player> <amount>` | `guild.transfer` | Transfer to player |
| `/guild logs` | `guild.use` | View guild operation logs |
| `/guild placeholder <player\|guild\|rank>` | `guild.use` | Get placeholders |
| `/guild time` | `guild.use` | View guild age |
| `/guild telemetry <accept\|decline\|reset>` | op | Opt in, decline, or reset anonymous bStats for this server |
| `/guild help` | `guild.use` | Show help |

#### `/guild relation` — Relations

| Command | Permission | Description |
|:-------:|:----------:|:-----------:|
| `/guild relation list` | `guild.relation` | List all relations |
| `/guild relation create <guild> [type]` | `guild.relation` | Create relation (default: ally) |
| `/guild relation accept <guild>` | `guild.relation` | Accept request |
| `/guild relation reject <guild>` | `guild.relation` | Reject request |
| `/guild relation delete <guild>` | `guild.relation` | Delete relation |

Relation types: `neutral`, `ally`, `enemy`, `war`, `truce`

#### `/guild economy` — Economy

| Command | Permission | Description |
|:-------:|:----------:|:-----------:|
| `/guild economy info` | `guild.economy` | View economy info |
| `/guild economy deposit <amount>` | `guild.economy` | Deposit funds |
| `/guild economy withdraw <amount>` | `guild.economy` | Withdraw funds |
| `/guild economy transfer <guild> <amount>` | `guild.economy` | Transfer to another guild |

### Admin Commands (`/guildadmin`)

| Command | Permission | Description |
|:-------:|:----------:|:-----------:|
| `/guildadmin` | `guild.admin` | Admin panel |
| `/guildadmin reload` | `guild.admin` | Reload runtime configs + languages (not DB/Bungee) |
| `/guildadmin list` | `guild.admin` | List all guilds |
| `/guildadmin info <guild>` | `guild.admin` | Guild details |
| `/guildadmin delete <guild>` | `guild.admin` | Force delete guild |
| `/guildadmin freeze <guild>` | `guild.admin` | Freeze guild |
| `/guildadmin unfreeze <guild>` | `guild.admin` | Unfreeze guild |
| `/guildadmin transfer <guild> <player>` | `guild.admin` | Transfer leadership |
| `/guildadmin economy <guild> <set\|add\|remove> <amount>` | `guild.admin` | Manage guild economy |
| `/guildadmin update` | `guild.admin` | Check for updates |
| `/guildadmin update download` | `guild.admin.update` | Show manual download links (no auto-download) |
| `/guildadmin test <gui\|economy\|relation>` | `guild.admin` | Run admin tests |
| `/guildadmin help` | `guild.admin` | Show help |

#### `/guildadmin relation`

| Command | Permission | Description |
|:-------:|:----------:|:-----------:|
| `/guildadmin relation gui` | `guild.admin` | Open relation management GUI |
| `/guildadmin relation list` | `guild.admin` | List all relations |
| `/guildadmin relation create <g1> <g2> <type>` | `guild.admin` | Create relation |
| `/guildadmin relation delete <g1> <g2>` | `guild.admin` | Delete relation |

### Module Management (`/guildmodule`)

| Command | Permission | Description |
|:-------:|:----------:|:-----------:|
| `/guildmodule list` | `guild.admin.module` | List loaded modules |
| `/guildmodule load <file.jar>` | `guild.admin.module` | Load a module |
| `/guildmodule unload <moduleId>` | `guild.admin.module` | Unload a module |
| `/guildmodule reload <moduleId>` | `guild.admin.module` | Reload a module |
| `/guildmodule info <moduleId>` | `guild.admin.module` | Module details |
| `/guildmodule cloud` | `guild.admin.module` | List cloud modules |
| `/guildmodule cloud download <moduleId>` | `guild.admin.module` | Show module download links (manual only) |

### World Management (`/guildworld`)

Permission: `guild.admin.world`. Aliases: `gworld`.  
Details: [GuildWorld_EN.md](./GuildWorld_EN.md).

| Command | Description |
|:-------:|:-----------:|
| `/guildworld create\|list\|info\|load\|unload\|delete` | Void world lifecycle |
| `/guildworld tp <world>` | Safe teleport |
| `/guildworld edit …` | Edit mode, selection, anchors, export preset |
| `/guildworld preset …` | List / paste / delete / bind presets |
| `/guildworld restore …` | Crash recovery |

### Guild War (`/guildwar`)

Permission: `guild.war` (`guild.war.admin` to force-end). Aliases: `gwar`.  
Details: [GuildWar_EN.md](./GuildWar_EN.md).

| Command | Description |
|:-------:|:-----------:|
| `/guildwar challenge <guild> [opts]` | Challenge (officer) |
| `/guildwar accept\|deny` | Accept / deny |
| `/guildwar join\|leave\|ready` | Sign up / early start |
| `/guildwar cancel\|status` | Cancel / status |
| `/guildwar admin end <id>` | Force end |

Aliases: `/g` = `/guild`, `/ga` = `/guildadmin`

### All Permission Nodes

| Permission | Default | Description |
|:----------:|:-------:|:-----------:|
| `guild.use` | true | Use guild system |
| `guild.create` | true | Create a guild |
| `guild.invite` | true | Invite players |
| `guild.kick` | true | Kick members |
| `guild.promote` | true | Promote members |
| `guild.demote` | true | Demote members |
| `guild.delete` | op | Delete guild |
| `guild.sethome` | true | Set guild home |
| `guild.home` | true | Teleport to guild home |
| `guild.relation` | true | Manage relations |
| `guild.economy` | true | Manage economy |
| `guild.deposit` | true | Deposit funds |
| `guild.withdraw` | true | Withdraw funds |
| `guild.transfer` | true | Transfer funds |
| `guild.admin` | op | Admin privileges |
| `guild.admin.module` | op | Module management |
| `guild.admin.update` | op | Download updates |
| `guild.admin.world` | op | World / preset management |
| `guild.war` | true | Guild war |
| `guild.war.admin` | op | Force-end guild war |

## Configuration

### config.yml (excerpt)

```yaml
database:
  type: sqlite     # sqlite or mysql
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

Run `/guildadmin reload` after editing for changes to take effect.

## Level Requirements

| Level | Cost | Max Members |
|:-----:|-----:|:-----------:|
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

Levels and costs are fully configurable in `config.yml`.

## PlaceholderAPI

See [PlaceholderAPI Reference](PLACEHOLDER_API.md) for the full variable list.

## Database

The plugin uses HikariCP connection pool with SQLite and MySQL support.

### Table Overview

| Table | Purpose |
|:-----:|:-------:|
| `guilds` | Guild master data (name, tag, description, leader, home, etc.) |
| `guild_members` | Guild members (UUID, role, join time) |
| `guild_applications` | Join applications |
| `guild_invites` | Invitation records (with expiration) |
| `guild_relations` | Guild relations (ally, enemy, war, truce) |
| `guild_economy` | Guild economy (balance, level, experience, max members) |
| `guild_contributions` | Member contribution records |
| `guild_logs` | Activity logs |
| `guild_currencies` | Virtual currencies (A/B/C coins, per member per guild) |
| `guild_member_investments` | Member investment tracking (deposits & withdrawals) |

## Building

Requirements: Java 17+, Maven 3.6+

```bash
git clone https://github.com/chenasyd/-GuildPlugin.git
cd GuildPlugin
mvn clean package -pl guild-plugin
```

Output: `guild-plugin/target/guild-plugin-{version}.jar`

To include example modules:

```bash
mvn clean package -pl guild-plugin -Pbuild-announcement-module
```

## Module SDK

See [SDK Developer Guide](SDK%20Developer-Guide.md) for module development documentation.

Modules support hot-load/unload/reload at runtime. The framework auto-cleans all registrations (listeners, tasks, commands, GUIs, placeholders, EventBus subscriptions) on unload. Folia compatibility is gated by the `folia-compatible` flag in `module.yml`, and ClassLoader leak detection warns about stale references across reloads.

### Module GUI Enhancement

Module GUIs support image mode (ImagoCore binding), Bedrock Edition forms (Cumulus provider), and server admin customization of items/text/flags via `gui-config.yml`.

## Version Naming Convention

GuildPlugin uses the following version naming rules:

| Type | Format | Example | Description |
|:----:|:------:|:-------:|:-----------:|
| Official release | `x.x.x` | `1.6.5` | Stable release |
| Official pre-release | `x.x.x-snapshot.N` | `1.6.7-snapshot.2` | Development build, N increments per snapshot |
| Third-party fork | `x.x.x-forkname.N` | `1.6.4-elaria.1` | Modified version, NOT officially maintained |

The `v` prefix (e.g. `v1.6.5`) is optional and automatically recognized — both `1.6.5` and `v1.6.5` are treated identically.

**For third-party developers**: If you fork and modify this plugin, you MUST change the version suffix to identify your fork. The format is `x.x.x-yourname.N` where `yourname` is your fork identifier (lowercase letters) and `N` is your fork's iteration number. For example, if you fork from `1.6.4` and your project is called "elaria", use `1.6.4-elaria.1`. This ensures the update checker can distinguish your version from official releases and warn users accordingly.

The update checker queries both GitHub and Modrinth simultaneously. If the local version does not match the official format (`x.x.x` or `x.x.x-snapshot.N`) and `update-check.skip-automatic-for-forks` is `true` (default), **automatic** remote checks are skipped and a console hint is logged; operators can still run `/guildadmin update` manually.

## Operator capabilities (`config.yml`)

| Section | Purpose |
|---------|---------|
| `operator-capabilities.enabled` | **Default `false`.** Master gate for outbound integrations: blocks `/guildadmin update`, `/guildmodule cloud`, automatic `update-check`, and telemetry prompts until enabled. Setting `true` + reload prints a **responsibility disclaimer** to console (server owner assumes compliance / third-party ToS). |
| `telemetry.enabled` | Effective only when the master gate is `true`; bStats opt-in prompt; upload after **Allow**. `/guild telemetry accept\|decline\|reset`. |
| `update-check.*` | Effective only when the master gate is `true`; startup/periodic GitHub + Modrinth checks; fork rules via `skip-automatic-for-forks`. |

### Please opt in to telemetry

Public stats: [Guild Plugin on bStats](https://bstats.org/plugin/bukkit/Guild%20Plugin/31803). Enabling telemetry shows which Paper / Folia / Leaf versions are actually in use, so compatibility work can follow real servers.

**Sent:** server software, Minecraft version, plugin version, online player count, Java/OS basics, approximate server location.  
**Never sent:** player names, UUIDs, chat, guild names, or player IP addresses.

Both switches default to `false`. Data is uploaded only after an operator accepts.

1. Edit `plugins/GuildPlugin/config.yml`:

```yaml
operator-capabilities:
  enabled: true
telemetry:
  enabled: true
  bstats-plugin-id: 31803
```

2. Run `/guildadmin reload` and read the console responsibility disclaimer.
3. Join as an OP, click **Allow**, or run `/guild telemetry accept`.

Stop later with `/guild telemetry decline`, or set either switch back to `false`.

## Links

- GitHub: [chenasyd/-GuildPlugin](https://github.com/chenasyd/-GuildPlugin)
- Issues: [Report bugs](https://github.com/chenasyd/-GuildPlugin/issues)
- Wiki: [Documentation](https://github.com/chenasyd/-GuildPlugin/wiki)

## License

GNU GPL v3.0
