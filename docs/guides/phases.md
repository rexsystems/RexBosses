---
title: Phases
description: Make a boss change as it loses health.
sidebar:
  order: 2
---

Each phase starts when health drops below `health-below` percent. Phases only go forward; healing never returns the boss to an easier phase. They are numbered in order of `health-below`, starting at 1, and the opening phase is 0. Abilities use these numbers in `phases: [1, 2]`.

```yaml
phases:
  enraged:
    health-below: 60
    message: '<red>The boss is enraged!'
    title: '<red><bold>ENRAGED'
    subtitle: '<gray>It hits harder now'
    sound: 'entity.wither.spawn 2 1'
    bar-color: PURPLE
    speed-multiplier: 1.2
    damage-multiplier: 1.3
    effects: ['strength:1']
    shield: 3s
    heal: 5%
    summon:
      type: ZOMBIE
      count: 3
      health: 30
    commands: []
```

If a big hit skips a phase, the boss goes straight to the deepest phase it reached.
