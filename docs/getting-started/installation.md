---
title: Installation
description: Put RexBosses on a server and spawn your first boss.
sidebar:
  order: 1
---

1. Put the RexBosses jar in `plugins/`
2. Restart the server
3. Stand where bosses should fight and run `/boss arena create spawn_arena 30`
4. Spawn a test boss with `/boss spawn frost_king` (it spawns where you stand)
5. Edit the files in `plugins/RexBosses/bosses/` and run `/boss reload`

Bosses ignore players in creative and spectator mode, so switch to survival to fight one.

Money rewards need Vault and an economy plugin. Without one, the console says so once and items, XP and commands still work.

Protection plugins can block boss spawns. If `/boss spawn` says the spawn was blocked, allow mob spawning in that region (for WorldGuard, the `mob-spawning` flag).
