---
title: Arenas and schedules
description: Fixed fighting areas and bosses that spawn on their own.
sidebar:
  order: 4
---

## Arenas

Stand in the middle of where the fight should happen and run:

```
/boss arena create frost_peak 30
```

A boss tied to an arena is pulled back to its spawn point if it leaves the radius, and players outside the radius can't damage it (turn this off with `damage.arena-only`). Bosses spawned with `/boss spawn <boss> <arena>`, from a schedule, or from an egg with `arena-only: true` are tied to an arena.

`/boss arena list`, `/boss arena tp <name>`, `/boss arena radius <name> <radius>` and `/boss arena delete <name>` manage them.

## Schedules

```yaml
schedule:
  enabled: true
  arena: frost_peak
  times: ['14:00', '20:00']
  days: [friday, saturday, sunday]
  min-players: 3
  warnings: [5m, 1m, 30s, 10s]
  skip-if-alive: true
```

Use `every: 3h` instead of `times` for a fixed interval from server start. `days` takes day names, `weekdays` or `weekends`; leave it empty for every day. Times use `schedule.timezone` from `config.yml`.

Players get a warning at each time in `warnings`. A spawn is skipped if fewer than `min-players` are online, or, with `skip-if-alive`, if the boss is still alive. `/boss next` and `%rexbosses_next_<boss>%` show the countdown.
