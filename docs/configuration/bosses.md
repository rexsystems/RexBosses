---
title: Boss files
description: Every option of a boss file.
sidebar:
  order: 2
---

`bosses/frost_king.yml` in the plugin folder explains every option with comments. This page is the short list.

## Basics

| Key | Example | Notes |
|---|---|---|
| `enabled` | `true` | `false` skips the file |
| `name` | `'<red><bold>Bandit'` | MiniMessage |
| `type` | `ZOMBIE` | Any mob |
| `health` | `5000` | Any amount; not limited by `spigot.yml` |
| `description` | list | Lines in the boss menu |
| `baby`, `glowing`, `silent`, `name-visible` | | |
| `immune-to` | `[FALL, FIRE]` | Damage causes that do nothing |
| `effects` | `['fire_resistance:1']` | Permanent effects, `type:level` |
| `ability-interval` | `3s` | Time between any two abilities |

## attributes

`damage`, `damage-multiplier`, `armor`, `armor-toughness`, `speed`, `knockback-resistance`, `follow-range`, `scale` and `max-damage-per-hit`. Leave one out to keep the mob's normal value.

## equipment

Slots `helmet`, `chestplate`, `leggings`, `boots`, `main-hand` and `off-hand`. Each is an item (below) with an optional `drop-chance` from 0 to 1 (default 0).

## Items

Items in equipment, rewards, eggs and menus all use the same keys: `material`, `amount` (or a range like `1-3`), `name`, `lore`, `enchantments` (`['sharpness:5']`), `glow`, `unbreakable`, `custom-model-data`, `color` (leather, `'#ff0000'`) and `flags`.

## boss-bar

`enabled`, `text` (placeholders `{name}`, `{health}`, `{max_health}`, `{percent}`, `{phase}`), `color`, `style` and `range`.

## aggro

`mode` is `NEAREST`, `TOP_DAMAGE`, `RANDOM` or `VANILLA`. `retarget` is how often it may switch.

## spawn

| Key | Default | Notes |
|---|---|---|
| `arena` | none | Default arena for schedules and console spawns |
| `max-alive` | `1` | Copies of this boss alive at once |
| `leash-radius` | `40` | Pulled home if it goes further (the arena radius is used when bigger) |
| `leash-heal` | `false` | Reset the fight when it is pulled home |
| `empty-timeout` | `2m` | Nobody fighting for this long... |
| `empty-action` | `HEAL` | ...then `HEAL`, `DESPAWN` or `NOTHING` |
| `despawn-after` | `0` | Escapes after this long; `0` is never |
| `spawn-shield` | `2s` | Can't be hurt right after spawning |
| `announce`, `lightning` | `true` | |
| `spawn-sound`, `death-sound` | | `sound volume pitch` |
| `spawn-message`, `death-message` | | Replace the messages from `config.yml` for this boss |
| `commands`, `death-commands` | | Console commands |

## egg

`enabled`, `item`, `arena-only` (only usable inside an arena), `cooldown` per player and `worlds`.

## Other sections

`phases`, `abilities`, `schedule` and `rewards` have their own guides. `drops` has `vanilla` (keep the mob's normal drops), `xp` and `minions` (let minions drop loot). `menu-icon` is the item shown in the boss menu.
