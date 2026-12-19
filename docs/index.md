---
title: RexBosses
description: Custom bosses with phases, abilities, schedules and top damage rewards for Paper, Purpur, and Folia.
---

RexBosses adds custom bosses that fight properly: health phases, abilities that warn before they land, minions, arenas, scheduled spawns, spawn eggs, and rewards split by damage place. It works out of the box with three example bosses.

Text uses MiniMessage. Legacy `&` codes, `&#RRGGBB`, and `#RRGGBB` also work.

## Files

```
plugins/RexBosses/
  config.yml
  arenas.yml
  data.db
  bosses/
    frost_king.yml
    infernal_golem.yml
    shadow_reaper.yml
```

`config.yml` holds settings, menus and messages. When an update adds new keys, they are added for you and the old file is kept as `config.yml.bak.<timestamp>`.

`bosses/` has one file per boss. The file name is the boss id, so `bosses/frost_king.yml` is `frost_king` in commands. The example files are only written the first time the folder is made, so bosses you delete stay deleted.

`arenas.yml` is written by `/boss arena create`.

`data.db` is the SQLite database with stats, unclaimed rewards and the last kill of each boss. Switch to MySQL in `config.yml` to share it between servers.

## How a fight works

1. A boss spawns from a command, an egg or a schedule, and everyone hears about it.
2. Players near the boss see its boss bar. The boss chases the nearest player, the top damager or a random one.
3. Every few seconds it uses an ability that fits its phase. Ground attacks show a red circle first.
4. As health drops it enters new phases: stronger, faster, with minions and new abilities.
5. When it dies, each player's damage place decides their rewards. Items that don't fit wait in `/boss claim`.
