# GuildPlugin Wiki

## Overview

GuildPlugin is a Minecraft guild system plugin providing complete guild management, modular extensions, and rich API support.

Documentation uses product-facing names only (no internal priority labels such as P0/P1/P2/P3 in user-facing wiki or README).

**Please enable anonymous telemetry if you can.** bStats reports server software, versions, and player counts only. Player names and chat are never sent. See [User Guide](./README_CN.md) / [Quick Start](./README_EN.md) for the three-step opt-in.

**What's new in 1.6.8**: watchdog-safe PlaceholderAPI and guild lookups (#42 / #43), non-blocking first membership load, guild-list currency NPE fix (#44). Guild API remains `1.6.7`.

**Privacy & updates (`config.yml`)**: Outbound features are **off by default** (`operator-capabilities.enabled: false`). Enable only after reading the console disclaimer. Then: bStats opt-in (`telemetry.enabled` + OP consent), `update-check.*`, `/guildadmin update`, `/guildmodule cloud` (manual download links only).

## Quick Start

- [User Guide](./README_CN.md) — Full documentation in Chinese
- [Quick Start](./README_EN.md) — Quick reference in English

## Features

- [GuildWorld — Void worlds & presets](./GuildWorld.md) ([EN](./GuildWorld_EN.md))
- [GuildWar — Fixed-map guild PVP](./GuildWar.md) ([EN](./GuildWar_EN.md))
- [Guild Territory — WorldGuard land claims](./GuildTerritory.md) ([EN](./GuildTerritory_EN.md))
- [Guild War walkthrough](./GuildWar-Walkthrough.md) ([EN](./GuildWar-Walkthrough_EN.md))
- [Guild Warehouse (NBTAPI)](./GuildWarehouse.md) ([EN](./GuildWarehouse_EN.md))
- [Builtin Activity / Contribution](./Guild-Activity.md) ([EN](./Guild-Activity_EN.md))
- [Builtin vs Example Modules](./Builtin-vs-Example-Modules.md) ([EN](./Builtin-vs-Example-Modules_EN.md))
- [Database backup & maintenance](./Database-Backup.md) ([EN](./Database-Backup_EN.md))
- [World / War API](./API-World-War.md) ([EN](./API-World-War_EN.md))
- [Cross-Server Guild War protocol (skeleton — **not production-wired**)](./CrossServer-War.md)

## Developer Documentation

- [SDK Developer Guide](./SDK%20Developer-Guide.md) — Module development (`guild-api.min` / `api-version`, GUI enhancement, Bedrock forms)
- [PlaceholderAPI Reference](./PLACEHOLDER_API.md) — PlaceholderAPI variable list

## Resources

- GitHub: [chenasyd/-GuildPlugin](https://github.com/chenasyd/-GuildPlugin)
- Issues: [Report a bug](https://github.com/chenasyd/-GuildPlugin/issues)

## License

GNU GPL v3.0
