---
title: Developer API
description: Events for other plugins.
sidebar:
  order: 4
---

RexBosses fires Bukkit events in `me.rexsystems.rexBosses.api`. Add RexBosses as a soft dependency and listen to them like any other event.

| Event | When | Cancellable |
|---|---|---|
| `BossSpawnEvent` | Before a boss spawns. Has the boss id, location and cause (`COMMAND`, `EGG`, `SCHEDULE`, `API`) | Yes |
| `BossAbilityEvent` | Before a boss uses an ability | Yes |
| `BossPhaseChangeEvent` | When a boss enters a new phase | No |
| `BossDeathEvent` | When a boss is killed. Has every damager in order, with damage and percent, the last hit and the fight length | No |

```java
@EventHandler
public void onBossDeath(BossDeathEvent event) {
    for (BossDeathEvent.Damager damager : event.getRanking()) {
        // damager.position(), damager.player(), damager.damage(), damager.percent()
    }
}
```

On Folia, events fire on the boss's region thread.
