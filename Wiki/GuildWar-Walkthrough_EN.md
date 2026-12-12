# Guild War — Operator Walkthrough

> Language: [中文](./GuildWar-Walkthrough.md) | **English**

Server-owner guide: **build a map** → **finish one match** → **report / season / optional rewards**.  
See also: [GuildWorld](./GuildWorld_EN.md), [GuildWar](./GuildWar_EN.md), [API](./API-World-War_EN.md).

> Cross-server war ([CrossServer-War](./CrossServer-War.md)) is a **proxy message skeleton only** — not production-wired. This page covers single-server `/guildwar` only.

---

## 0. Checklist

| Item | Requirement |
|------|-------------|
| Plugin | GuildPlugin loaded; no Folia “gworld unsupported” warning (or use Paper/Spigot) |
| Permissions | Admin: `guild.admin.world`; fight: `guild.war`; force-end: `guild.war.admin` |
| Guilds | At least **2 guilds**, officers online; ≥1 member per side ready to join |
| Config | Edit `plugins/GuildPlugin/config.yml`, then `/guildadmin reload` or restart |
| Economy (optional) | Vault + economy plugin if testing `rewards` payouts |

Suggested test config (`score-to-win` may be lower than the default `20`):

```yaml
guild-war:
  enabled: true
  default-preset: "demo_arena"
  max-per-team: 5
  signup-seconds: 60
  countdown-seconds: 10
  challenge-timeout-seconds: 120
  default-mode: first
  score-to-win: 5
  timed-duration-seconds: 600
  survive-duration-seconds: 600
  friendly-fire: false
  keep-inventory: true
  max-concurrent: 3
  eliminate-to-spectator: true
  arena-protect: true
  broadcast-report: true
  season:
    id: "default"
  rewards:
    enabled: false
    winner-vault: 0
    loser-vault: 0
    winner-guild-bank: 0
    contribution-win: 10
    contribution-per-kill: 1

world:
  safety:
    fallback-world: "world"
  arena:
    post-match: destroy
```

---

## 1. Build a preset (admin, ~10–30 min)

Goal: `plugins/GuildPlugin/worlds/presets/demo_arena.gws` + `demo_arena.yml`.

### 1.1 Create edit world

```text
/guildworld edit create demo_build
```

You are teleported into a void edit world (name like `gw_demo_build`).

### 1.2 Build the arena

A platform spawns under you. Build a small PVP layout (platform, cover, height changes). Start small for flow testing; scale up for production.

### 1.3 Selection wand

```text
/guildworld edit wand
```

- **Left-click** block = Pos1  
- **Right-click** block = Pos2  
- Chat shows selection volume; stay under `world.schematic.max-volume`.

Or stand on corners:

```text
/guildworld edit pos1
/guildworld edit pos2
```

### 1.4 Spawns (important)

At team A spawn, facing the fight direction:

```text
/guildworld edit setspawn a
```

Then team B:

```text
/guildworld edit setspawn b
```

Optional spectator:

```text
/guildworld edit setspawn spectator
```

> Without B spawn, both teams may land at A / paste origin — always set A and B for tests.

### 1.5 Export preset

```text
/guildworld edit save demo_arena
```

Check:

```text
/guildworld preset info demo_arena
/guildworld preset list
```

Optional paste test:

```text
/guildworld create test_paste --preset demo_arena
/guildworld tp test_paste
/guildworld delete test_paste --force
/guildworld edit leave
```

---

## 2. Before the fight

### 2.1 Roles

| Role | Action |
|------|--------|
| Guild A officer | `challenge` |
| Guild B officer | `accept` / `deny` |
| Members who should fight | `join` (others **will not** enter) |
| Both officers | `ready` to skip signup wait (both ready + ≥1 per side) |

### 2.2 Challenge (guild A officer)

```text
/guildwar challenge <guildB> --preset demo_arena --mode first --max 5 --score 5
```

| Flag | Meaning |
|------|---------|
| `--preset` | Preset name (omit if `default-preset` is set) |
| `--mode first` | First to N kills |
| `--mode timed` | Timed score |
| `--mode survive` | Elimination on death |
| `--max` | Per-team player cap |
| `--score` | Score to win (`first`) |
| `--time` | Seconds (`timed` / `survive`) |

Guild B gets a notice. No `accept` before `challenge-timeout-seconds` → auto cancel.

### 2.3 Accept (guild B officer)

```text
/guildwar accept
/guildwar deny
```

### 2.4 Signup (members)

```text
/guildwar join
/guildwar leave          # signup phase only
/guildwar status
```

### 2.5 Early start (optional)

After ≥1 `join` on each side, **both** officers run:

```text
/guildwar ready
```

Otherwise wait for `signup-seconds`; if one side has 0 players, the match is cancelled.

Officers may cancel before start:

```text
/guildwar cancel
```

---

## 3. Arena & combat

Automatic flow:

1. Create BATTLE void world and paste `demo_arena`  
2. TP signed-up players to A / B spawns  
3. In-arena countdown (`countdown-seconds`) — **no damage** yet  
4. ACTIVE phase after “fight” message  

### 3.1 Arena protect (`arena-protect`)

Default **on**. During `PREPARING` / `COUNTDOWN` / `ACTIVE`:

- Non-privileged players cannot break, place, or use buckets  
- Bypass: `guild.admin` / `guild.admin.world`  

Unrelated to diplomatic `RelationType.WAR` or `guild.home-protect`.

### 3.2 Score modes (`first` / `timed`)

- Kills add score; friendly fire off by default  
- Respawn at team spawn (`keep-inventory` per match config)  
- `first`: reach `score-to-win`, no time limit  
- `timed`: higher score when time expires  

### 3.3 Survive mode (`survive`)

- Death = eliminate → spectator or fallback (`eliminate-to-spectator`)  
- Last team standing wins; timeout uses survivors / kills as fallback  

### 3.4 Incidents

| Case | Action |
|------|--------|
| Stuck / need abort | Admin: `/guildwar admin end <id>` (id from `status`) |
| Arena creation failed | Check console; preset `.gws`, world system enabled |
| Void fall | Check setspawn / paste height; platform size in edit world |

---

## 4. After the match

Order of operations:

1. **Broadcast** winner and score  
2. If `broadcast-report: true`, short **report lines** (kill breakdown)  
3. Fire `WarMatchEndEvent` (modules / custom rewards; see [API](./API-World-War_EN.md))  
4. Async DB: `war_matches` / `war_match_players` + `war_season_stats`  
5. TP players to `fallback-world`  
6. Destroy instance world (`post-match: destroy`)  
7. Preset `demo_arena` **kept** for the next match  

### 4.1 Reports

```text
/guildwar report          # your latest match
/guildwar report <id>     # by report ID (#{id} in broadcast)
```

### 4.2 Season board

```text
/guildwar season
```

Opens season GUI (console: list). Wins/losses/kills use `guild-war.season.id` (default `default`).  
PlaceholderAPI: `%guild_war_wins%`, `%guild_war_losses%`, `%guild_war_kills%`, `%guild_war_matches%`, `%guild_war_season%`.

### 4.3 Built-in rewards (optional)

Default `rewards.enabled: false`: events and reports still run; **no** Vault / guild bank payout.

To test payouts:

```yaml
guild-war:
  rewards:
    enabled: true
    winner-vault: 100
    loser-vault: 0
    winner-guild-bank: 50
    contribution-win: 10
    contribution-per-kill: 1
```

Then `/guildadmin reload` and play again. Custom loot: listen to `WarMatchEndEvent`.

---

## 5. Minimal 2-player script

1. Finish §1; set `default-preset: demo_arena`, `score-to-win: 3`, `rewards.enabled: false`  
2. Player A (guild A officer), Player B (guild B officer) online  
3. A: `/guildwar challenge <guildB> --mode first --max 1 --score 3`  
4. B: `/guildwar accept`  
5. Both: `/guildwar join` then `/guildwar ready`  
6. Fight until one side reaches 3 kills  
7. Confirm return + arena gone: `/guildworld list`  
8. `/guildwar report` then `/guildwar season` (winner wins +1)  

Optional: enable rewards with `winner-vault: 100` and re-test.

---

## 6. Common failures

| Symptom | Likely cause |
|---------|----------------|
| No preset | Missing `default-preset` and no `--preset` |
| Preset missing schematic | `save` failed or name mismatch |
| Officer-only errors | Members cannot challenge/accept |
| No signup match | Not accepted yet, or already fighting |
| Team full | Over `--max` / `max-per-team` |
| Folia cannot create worlds | Version not in supported list |
| Chinese UI on English server | Player language not `en`; ensure `lang/core/en.yml` has `war.*` |
| No report found | No finished match yet, or wrong id |
| Empty season board | No ended matches for this `season.id` |
| Rewards on but no money | `enabled` false, amount 0, no Vault, or player offline |
| Can break blocks in arena | `arena-protect: false` or admin bypass |

---

## 7. Links

| Doc / path | Content |
|------------|---------|
| `plugins/GuildPlugin/config.yml` | `world` / `guild-war` |
| `plugins/GuildPlugin/worlds/presets/` | `.gws` + `.yml` |
| `plugins/GuildPlugin/lang/core/en.yml` | `world.*` / `war.*` messages |
| [GuildWorld_EN.md](./GuildWorld_EN.md) | Worlds |
| [GuildWar_EN.md](./GuildWar_EN.md) | War config & commands |
| [API-World-War_EN.md](./API-World-War_EN.md) | API / events |
| [CrossServer-War.md](./CrossServer-War.md) | Cross-server skeleton |

---

## 8. Acceptance checklist

| Item | Expected | OK |
|------|----------|----|
| Finish a match | Broadcast; return to fallback; arena world gone | ☐ |
| `broadcast-report` | Short report lines after end | ☐ |
| `/guildwar report` | Latest match / by id | ☐ |
| `/guildwar season` | GUI or list; winner wins +1 | ☐ |
| `rewards.enabled: false` | Events/reports, no Vault payout | ☐ |
| `rewards.enabled: true` + Vault | Winner money/contribution (amount > 0) | ☐ |
| `arena-protect` | Non-admin cannot break/bucket in ACTIVE | ☐ |