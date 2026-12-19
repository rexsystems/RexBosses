---
title: Abilities
description: The 18 ability types and their options.
sidebar:
  order: 1
---

Abilities go under `abilities:`. The key is a name you choose; `type` picks what it does. Every option has a default that suits the type, so two lines can be enough.

```yaml
abilities:
  slam:
    type: SHOCKWAVE
    damage: 8
    warning: 1s
```

## Shared options

| Option | Notes |
|---|---|
| `cooldown` | Time before this ability can run again |
| `chance` | Percent chance each time it could run |
| `phases` | Only in these phases. 0 is the opening phase, then 1, 2... in order of `health-below` |
| `min-health`, `max-health` | Only when the boss's health percent is in this range |
| `range` | How far it reaches |
| `target` | `NEAREST`, `FARTHEST`, `RANDOM`, `ALL`, `TARGET` (current target) or `TOP_DAMAGE` |
| `max-targets` | Most players hit |
| `damage`, `radius`, `knockback`, `vertical` | |
| `warning` | Time a red circle shows before it lands, so players can dodge |
| `message`, `title`, `subtitle`, `sound` | Shown to players fighting the boss |
| `particle` | Particle name, or a section with `type`, `color`, `size`, `count`, `spread`, `speed` |
| `warning-particle`, `warning-color` | The dodge circle |

## Types

| Type | Does | Extra options |
|---|---|---|
| `LIGHTNING` | Lightning where each target stood | `fire` |
| `PROJECTILE` | Shoots at targets | `projectile` (`FIREBALL`, `SMALL_FIREBALL`, `WITHER_SKULL`, `ARROW`, `SNOWBALL`, `DRAGON_FIREBALL`, `TRIDENT`, `SHULKER_BULLET`, `LLAMA_SPIT`, `WIND_CHARGE`), `count`, `speed`, `spread`, `power` |
| `SHOCKWAVE` | Slam around the boss | |
| `METEOR` | Rocks fall where circles were | `count`, `fire` |
| `LASER` | Beam that locks on, then fires along the line | `fire` |
| `PULL` | Drags players to the boss | |
| `THROW` | Throws targets up | |
| `LEAP` | Jumps at a target and slams on landing | |
| `TELEPORT` | Blinks near a target | `mode`: `BEHIND`, `TO` or `RANDOM` |
| `SUMMON` | Calls minions | `minion` section, `count`, `max-alive` |
| `POTION` | Effects on targets | `effects: ['slowness:2:5']` (type, level, seconds) |
| `BUFF` | Effects on the boss | `effects`, `duration` |
| `HEAL` | Heals the boss | `amount` (`500` or `10%`) |
| `SHIELD` | Can't be hurt for a while | `duration` |
| `FREEZE` | Freezes and slows targets | `duration` |
| `FIRE` | Sets targets on fire | `fire` |
| `EXPLOSION` | Explosion that breaks no blocks | `power` |
| `COMMAND` | Console commands per target | `commands` with `{player}` |

## Minions

```yaml
minion:
  type: VEX
  name: '<gray>Spirit'
  health: 20
  damage: 4
  speed: 0.3
  lifetime: 30s
  effects: ['speed:1']
  equipment: {}
  drops: false
```

Minions never hurt their boss, die with it and don't count for rewards.
