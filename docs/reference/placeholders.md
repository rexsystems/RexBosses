---
title: Placeholders
description: PlaceholderAPI placeholders.
sidebar:
  order: 3
---

Needs PlaceholderAPI. Every placeholder reads from memory, so they are safe in scoreboards, tab lists and holograms.

| Placeholder | Value |
|---|---|
| `%rexbosses_kills%` | Your boss kills |
| `%rexbosses_kills_<boss>%` | Your kills of one boss |
| `%rexbosses_damage%`, `%rexbosses_damage_<boss>%` | Damage you dealt |
| `%rexbosses_mvp%`, `%rexbosses_mvp_<boss>%` | Fights you finished first in damage |
| `%rexbosses_pending%` | Your unclaimed reward items |
| `%rexbosses_active%` | Bosses alive now |
| `%rexbosses_alive_<boss>%` | Copies of a boss alive now |
| `%rexbosses_health_<boss>%` | Health of the living boss |
| `%rexbosses_max_health_<boss>%` | Max health |
| `%rexbosses_percent_<boss>%` | Health percent |
| `%rexbosses_phase_<boss>%` | Current phase, starting at 1 |
| `%rexbosses_next_<boss>%` | Time until the next scheduled spawn, like `1h 5m` |
| `%rexbosses_next_seconds_<boss>%` | The same in seconds, `-1` when not scheduled |
| `%rexbosses_last_<boss>%` | MVP of the last kill |
| `%rexbosses_fight_rank_<boss>%` | Your damage place in the current fight |
| `%rexbosses_fight_damage_<boss>%` | Your damage in the current fight |
| `%rexbosses_fight_percent_<boss>%` | Your share of the damage in the current fight |
| `%rexbosses_top_<metric>_<n>_name%` | Name in place `n` across all bosses |
| `%rexbosses_top_<metric>_<n>_value%` | Value in place `n` across all bosses |
| `%rexbosses_top_<boss>_<metric>_<n>_name%` | Name in place `n` for one boss |
| `%rexbosses_top_<boss>_<metric>_<n>_value%` | Value in place `n` for one boss |

`<metric>` is `kills`, `damage` or `mvp`. Leaderboards refresh every `leaderboard.refresh` and hold `leaderboard.size` places.
