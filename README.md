<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.20.1+-green?style=for-the-badge&logo=minecraft" alt="Minecraft 1.20.1+"/>
  <img src="https://img.shields.io/badge/API-Spigot%20%7C%20Folia-orange?style=for-the-badge" alt="Spigot | Folia"/>
  <img src="https://img.shields.io/badge/Version-1.6.8-blue?style=for-the-badge" alt="Version 1.6.8"/>
  <img src="https://img.shields.io/badge/License-GPL%20v3-red?style=for-the-badge" alt="GPL v3"/>
  <img src="https://img.shields.io/badge/Java-17%2B-brightgreen?style=for-the-badge" alt="Java 17+"/>
</p>

# GuildPlugin

A feature-complete Minecraft guild/faction system with economy, relations, leveling, full GUI, and modular SDK support. Supports both Spigot and Folia — free and open-source.

> Documentation: [User Guide](./Wiki/README_CN.md) | [Quick Start](./Wiki/README_EN.md) | [SDK Developer Guide](./Wiki/SDK%20Developer-Guide.md) | [GuildWorld](./Wiki/GuildWorld.md) ([EN](./Wiki/GuildWorld_EN.md)) | [GuildWar](./Wiki/GuildWar.md) ([EN](./Wiki/GuildWar_EN.md))

> **Please enable anonymous telemetry if you can.** bStats only reports server software, Minecraft/plugin versions, and player counts. Player names and chat are never sent. After upgrading to 1.6.8, follow the three steps in [Telemetry](#telemetry-bstats).

## What's new in 1.6.8

- PlaceholderAPI, permission checks, and guild lookups no longer wait on JDBC on the game thread, fixing the watchdog freeze in #42 / #43
- First membership load no longer blocks chat, home, warehouse, GUI, or territory actions; players see `general.data-loading` until data is ready
- Guild list no longer throws NPE when Vault returns a null currency name (#44)
- Guild API stays `1.6.7`; modules with `guild-api.min: 1.6.3` continue to load
- Anonymous telemetry stays opt-in. After upgrading, please consider turning it on so compatibility work can follow real Paper / Folia servers

## Features

- **Guild Management** — create, disband, member management, role-based permission system
- **Economy System** — fund management, deposit/withdraw, Vault integration
- **Relationship System** — ally, hostile, war, truce between guilds
- **Level System** — guild growth with increasing max member caps
- **Full GUI** — intuitive graphical interface for all operations
- **Multi-language** — **26** bundled languages (中文, English, Polski, Português (Brasil), Deutsch, Français, Español, 日本語, 한국어, and more)
- **Worlds & Guild War** — void arenas, `.gws` presets, fixed-map team PVP (`/guildworld`, `/guildwar`); cross-server war is a **proxy protocol skeleton only** (not production-wired — see [CrossServer-War](./Wiki/CrossServer-War.md))
- **Async Database** — HikariCP connection pool, MySQL/SQLite support
- **Modular SDK** — external module development with full API coverage (6 example modules)
- **CustomGUI System** — modules register/open/unregister custom GUIs (**`moduleId` required** for hot-unload cleanup)
- **EventBus** — loose-coupled inter-module communication with per-module subscription tracking
- **ServiceContainer** — modules access core system services via DI
- **Hot-load Modules** — add/remove modules at runtime via `/guildmodule`, no server restart needed
- **Module Lifecycle Safety** — auto-cleanup of listeners, tasks, commands, GUIs, and placeholders on unload; Folia compatibility guard; ClassLoader leak detection
- **Module GUI Enhancement** — image mode (ImagoCore), Bedrock Edition forms (Cumulus), and server admin config override via `gui-config.yml`

## Compatibility

| Software | Version |
|:--------:|:-------:|
| [Spigot](https://www.spigotmc.org) | 1.20.1+ |
| [PaperMC](https://papermc.io/downloads/paper) | 1.20.1+ |
| [Purpur](https://purpurmc.org) | 1.20.1+ |
| [Folia](https://papermc.io/software/folia) | Core runs on Folia; **`/guildworld` NMS bridge** only on whitelist versions (see below) |

Folia multi-world (`gworld`) whitelist is defined in `ServerUtils.FOLIA_SUPPORTED_VERSIONS` (e.g. 1.19.4, 1.20.4, 1.20.6, 1.21.x, 26.1.x). **1.20.1 is intentionally not included** — the plugin loads, but world create/load stays disabled on unsupported Folia builds.

## Integrations

| Plugin | Type |
|:------:|:----:|
| [Vault](https://www.spigotmc.org/resources/vault.34315/) | Economy |
| [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) | Placeholders |

## Installation

1. Download the latest release from [Releases](https://github.com/chenasyd/-GuildPlugin/releases)
2. Place `guild-plugin-{version}.jar` in your server's `plugins/` folder
3. Restart the server
4. Configure `plugins/GuildPlugin/config.yml` to your needs
5. Run `/guildadmin reload` to apply configuration changes (runtime configs + languages; does **not** reconnect DB/Bungee)

> ⚠️ **When upgrading the plugin**: Always back up your configuration and data first. It is recommended to delete `messages_*.yml` files and let the plugin regenerate them — this ensures all new messages are included and avoids display errors.

## Building from source

**Requirements:** Java 17+, Maven 3.8+

ImagoCore is an optional compile-time dependency resolved from `guild-plugin/libs/` (see [guild-plugin/libs/README.md](guild-plugin/libs/README.md)).

```bash
git clone https://github.com/chenasyd/-GuildPlugin.git
cd -GuildPlugin
mvn clean install -pl guild-plugin -am
```

This runs unit tests and builds `guild-sdk`, `guild-comm`, and `guild-plugin`. Output JAR:

`guild-plugin/target/guild-plugin-*.jar`

Full multi-module build (includes Bungee bridge):

```bash
mvn clean install
```

Example modules (optional):

```bash
mvn clean package -pl guild-plugin -am -Pbuild-announcement-module
```

## Commands

> Aliases: `/g` → `/guild`, `/ga` → `/guildadmin`.

### Player Commands (`/guild`)

| Command | Permission | Description |
|:-------:|:----------:|:-----------:|
| `/guild` | `guild.use` | Open main GUI |
| `/guild create <name>` | `guild.create` | Create a guild |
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
| `/guild delete confirm` | `guild.delete` | Confirm guild deletion |
| `/guild delete cancel` | `guild.delete` | Cancel guild deletion |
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
| `guild.admin.update` | op | Check updates & view manual download links |

## Version Naming Convention

| Type | Format | Example |
|:----:|:------:|:-------:|
| Official release | `x.x.x` | `1.6.5` |
| Official pre-release | `x.x.x-snapshot.N` | `1.6.7-snapshot.2` |
| Third-party fork | `x.x.x-forkname.N` | `1.6.4-elaria.1` |

The `v` prefix is optional and auto-recognized (`v1.6.5` = `1.6.5`). Third-party forks MUST use a custom suffix (`x.x.x-yourname.N`) to distinguish from official releases. The update checker queries GitHub and Modrinth simultaneously; fork builds skip **automatic** remote checks by default (`update-check.skip-automatic-for-forks`) while `/guildadmin update` remains available.

## Telemetry (bStats)

Anonymous [bStats](https://bstats.org/plugin/bukkit/Guild%20Plugin/31803) helps us see which Minecraft versions and server software are actually running GuildPlugin. Please enable it on public and test servers when your policy allows.

**What is sent:** server software, Minecraft version, plugin version, online player count, Java/OS basics, and approximate server location.  
**What is never sent:** player names, UUIDs, chat, guild names, or IP addresses of players.

Telemetry stays **opt-in**. Both config switches default to `false`. Data is uploaded only after an operator accepts.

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

Useful commands: `/guild telemetry accept`, `/guild telemetry decline`, `/guild telemetry reset`.  
To stop later, set either switch back to `false` or run `/guild telemetry decline`.

## Links

- **GitHub**: [chenasyd/-GuildPlugin](https://github.com/chenasyd/-GuildPlugin)
- **Issues**: [Report a bug](https://github.com/chenasyd/-GuildPlugin/issues)
- **Wiki**: [Documentation](https://github.com/chenasyd/-GuildPlugin/wiki)

## bStats

[![bStats](https://bstats.org/signatures/bukkit/Guild%20Plugin.svg)](https://bstats.org/plugin/bukkit/Guild%20Plugin/31803) — please opt in after enabling `operator-capabilities.enabled` and `telemetry.enabled`, then accepting the OP prompt.

## License

This project is licensed under the [GNU GPL v3.0](LICENSE).
