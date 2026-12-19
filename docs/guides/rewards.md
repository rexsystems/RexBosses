---
title: Rewards
description: Pay players by how much damage they did.
sidebar:
  order: 3
---

```yaml
rewards:
  min-damage-percent: 3
  tiers:
    '1':
      message: '<gold>You were the MVP!'
      money: 5000
      xp: 300
      commands: ['crate key give {player} legendary 1']
      items:
        - material: DIAMOND
          amount: 8
        - material: ENCHANTED_GOLDEN_APPLE
          chance: 15
    '2-3':
      money: 2500
    '4+':
      money: 500
    participants:
      rolls: 1
      items:
        - material: GOLD_INGOT
          amount: 8
          chance: 70
        - material: TOTEM_OF_UNDYING
          chance: 30
    last-hit:
      items:
        - material: NETHER_STAR
```

## Tier keys

| Key | Who |
|---|---|
| `1`, `2`, ... | That damage place |
| `2-3` | A range of places |
| `4+` | That place and below |
| `top-5` | Places 1 to 5 |
| `participants` | Everyone who reached `min-damage-percent` |
| `last-hit` | The player who landed the killing blow |

Players get every tier they match. Everyone needs at least `min-damage-percent` of the total damage to get anything, the last hit included, so one arrow at the end earns nothing.

## Tier options

- `money`: Vault money
- `xp`: experience points
- `commands`: console commands. Placeholders: `{player}`, `{uuid}`, `{boss}`, `{rank}`, `{damage}`, `{percent}`, plus PlaceholderAPI
- `items`: each item rolls its own `chance` (default 100)
- `rolls`: instead, pick this many items from the list, weighted by `chance`
- `message`: sent to the player

Items go straight into the inventory. What doesn't fit, and everything for players who left before the boss died, waits in `/boss claim` (or drops, if `rewards.full-inventory` is `drop`). Players are reminded about unclaimed items when they join.
