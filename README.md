<p align="center">
  <img src=".github/icon.png" alt="RexBosses" width="128">
</p>

# RexBosses

Custom bosses for Paper, Purpur, and Folia. Bosses with real fights: health phases, 18 kinds of abilities with warning circles you can dodge, minions, arenas, scheduled spawns, spawn eggs, and rewards split by who did the most damage. Everything most servers need from MythicMobs plus a spawner addon plus a damage reward addon, in one plugin that works out of the box.

<p>
  <img src="https://img.shields.io/badge/Minecraft-1.21%20to%2026.x-62B47A?style=for-the-badge" alt="Minecraft 1.21 to 26.x">
  <img src="https://img.shields.io/badge/Java-21-blue?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Folia-supported-8A2BE2?style=for-the-badge" alt="Folia supported">
</p>

## Features

**Bosses**
- One YAML file per boss in `bosses/`, with three finished examples (Frost King, Infernal Golem, Shadow Reaper)
- Any mob type, custom name, scale, armor, speed, damage, knockback resistance, gear with enchantments and colours, permanent effects and damage immunities
- Any amount of health. Bosses keep their own health pool, so 50,000 health works without editing `spigot.yml`
- Boss bar with colour, style, range and your own text, shown only to players near the boss
- Aggro modes: nearest player, top damager, random, or vanilla

**Fights**
- Phases by health percent with messages, titles, sounds, boss bar colour, speed and damage boosts, shields, heals, minions and commands
- 18 ability types: lightning, projectiles (fireballs, arrows, skulls, snowballs, tridents, wind charges...), shockwave, meteor shower, laser beam, pull, throw, leap slam, teleport, summon, potion debuffs, self buffs, heal, shield, freeze, fire, explosion and console commands
- Ground attacks show a warning circle first, so good players can dodge them
- Cooldowns, chances, phase limits, health limits and targeting (nearest, farthest, random, all, current target, top damager) per ability
- Minions that die with the boss and never drop loot unless you allow it

**Fair and safe**
- Arenas: the boss is pulled back if it leaves, and players outside can't damage it
- Anti-cheese: the boss comes for players who hit it from places it can't reach
- Empty arena reset: heal or despawn the boss when nobody fights it
- No block damage from boss explosions, no sunlight burning, no portal travel, no name tags, leads or taming, no slime splitting or creeper suicide
- Leftover bosses from a crash are removed when their chunk loads
- Optional damage cap per hit, and creative mode damage doesn't count

**Spawning**
- `/boss spawn`, spawn eggs (with cooldowns, world and arena limits), and schedules
- Schedules at set times on set days, or every few hours, in your time zone, with countdown warnings and a minimum player count

**Rewards**
- Tiers by damage place: `1`, `2-3`, `4+`, `top-5`, `participants` and `last-hit`
- Money (Vault), XP, items with chances or weighted rolls, and console commands with PlaceholderAPI support
- Minimum damage share to qualify, so nobody gets loot for one arrow
- Items that don't fit, and rewards for players who logged off, wait safely in `/boss claim`
- Death announcement with the top damagers, fight time and final blow

**Stats and menus**
- Kills, damage and MVP finishes per boss, stored in SQLite or MySQL, off the main thread
- Boss menu with live status and next spawn, leaderboard menu with player heads, and a claim menu
- PlaceholderAPI placeholders for stats, leaderboards, live boss health and spawn timers
- Bukkit events (`BossSpawnEvent`, `BossDeathEvent`, `BossPhaseChangeEvent`, `BossAbilityEvent`) for other plugins, like quests and battle passes

## Requirements

- Java 21
- Paper, Purpur, or Folia 1.21 or newer
- Optional: Vault and an economy plugin for money rewards, PlaceholderAPI for placeholders

## Install

1. Put the jar in `plugins/`
2. Restart
3. Stand where a boss should fight and run `/boss arena create <name> 30`
4. Try a boss: `/boss spawn frost_king`
5. Edit `plugins/RexBosses/bosses/*.yml` and run `/boss reload`

## Commands

| Command | Permission |
|---|---|
| `/boss` | `rexbosses.use` (opens the menu) |
| `/boss list`, `/boss info <boss>`, `/boss next` | `rexbosses.use` |
| `/boss top [boss] [kills\|damage\|mvp]` | `rexbosses.top` |
| `/boss stats [player]` | `rexbosses.use`, others need `rexbosses.stats.others` |
| `/boss claim` | `rexbosses.claim` |
| `/boss spawn <boss> [arena]` | `rexbosses.admin.spawn` |
| `/boss kill <boss\|all>` | `rexbosses.admin.kill` |
| `/boss egg <boss> [player] [amount]` | `rexbosses.admin.egg` |
| `/boss active` | `rexbosses.admin` |
| `/boss arena <create\|delete\|list\|tp\|radius>` | `rexbosses.admin.arena` |
| `/boss resetstats <player\|all> [boss] confirm` | `rexbosses.admin.reset` |
| `/boss reload` | `rexbosses.admin.reload` |

Aliases: `/rexbosses`, `/bosses`, `/rb`. Spawn eggs need `rexbosses.egg.use` (on by default) or `rexbosses.egg.use.<boss>`.

## Placeholders

| Placeholder | Value |
|---|---|
| `%rexbosses_kills%`, `%rexbosses_kills_<boss>%` | Boss kills |
| `%rexbosses_damage%`, `%rexbosses_damage_<boss>%` | Damage dealt to bosses |
| `%rexbosses_mvp%`, `%rexbosses_mvp_<boss>%` | Fights finished first in damage |
| `%rexbosses_pending%` | Unclaimed reward items |
| `%rexbosses_active%` | Bosses alive now |
| `%rexbosses_alive_<boss>%` | How many of that boss are alive |
| `%rexbosses_health_<boss>%`, `%rexbosses_percent_<boss>%`, `%rexbosses_phase_<boss>%` | Live health and phase |
| `%rexbosses_next_<boss>%`, `%rexbosses_next_seconds_<boss>%` | Time until the next scheduled spawn |
| `%rexbosses_last_<boss>%` | MVP of the last kill |
| `%rexbosses_fight_rank_<boss>%`, `%rexbosses_fight_damage_<boss>%`, `%rexbosses_fight_percent_<boss>%` | Your place in the current fight |
| `%rexbosses_top_<kills\|damage\|mvp>_<n>_<name\|value>%` | Leaderboard across all bosses |
| `%rexbosses_top_<boss>_<kills\|damage\|mvp>_<n>_<name\|value>%` | Leaderboard for one boss |

## Making a boss

Copy an example file in `bosses/`, rename it (the file name is the boss id), and change what you like. `frost_king.yml` explains every option. The smallest working boss is:

```yaml
name: '<red><bold>Bandit Chief'
type: PILLAGER
health: 800
abilities:
  volley:
    type: PROJECTILE
    projectile: ARROW
    count: 3
rewards:
  tiers:
    '1':
      money: 1000
```

Problems in a boss file are listed in the console on start and on `/boss reload`; the other bosses still load.

## Build

```
mvn clean package
```

## License

AGPL-3.0. See [LICENSE](LICENSE).
