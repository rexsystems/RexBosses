---
title: Settings
description: The options in config.yml.
sidebar:
  order: 1
---

| Option | Default | What it does |
|---|---|---|
| `storage.type` | `sqlite` | `sqlite` or `mysql` (MariaDB works too) |
| `schedule.timezone` | `server` | Time zone for scheduled spawns, like `Europe/Bucharest` |
| `bosses.tick-rate` | `10` | Ticks between boss brain updates |
| `bosses.max-active` | `10` | Most bosses alive at once |
| `bosses.announce-range` | `-1` | `-1` tells everyone about spawns and deaths; a number limits it to that radius |
| `bosses.block-damage` | `false` | Let boss explosions break blocks |
| `bosses.minions-friendly` | `true` | Minions never hurt their boss or each other |
| `damage.arena-only` | `true` | Players outside a boss's arena can't hurt it |
| `damage.ignore-creative` | `true` | Creative mode damage doesn't count for rewards |
| `damage.count-pets` | `true` | Pet damage counts for the owner |
| `rewards.min-damage-percent` | `3` | Default share of the damage needed for rewards |
| `rewards.full-inventory` | `claim` | `claim` keeps extra items in `/boss claim`, `drop` drops them |
| `rewards.death-message-top` | `3` | Top damagers listed in the death message |
| `leaderboard.size` | `10` | Players in `/boss top` and the top placeholders |
| `leaderboard.refresh` | `60s` | How often the top placeholders refresh |
| `anti-cheese.enabled` | `true` | The boss comes for players who hit it from places it can't reach |
| `anti-cheese.stuck-time` | `8s` | How long the boss may go without landing a hit while it is attacked |
| `anti-cheese.action` | `TELEPORT` | `TELEPORT` the boss to the player or `PULL` the player to the boss |

`menus` changes menu titles, the boss lore and every button. `messages` holds every message. A message starts with the prefix unless its first line begins with `<noprefix>`.
