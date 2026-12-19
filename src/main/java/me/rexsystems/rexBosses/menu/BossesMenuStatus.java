package me.rexsystems.rexBosses.menu;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.boss.ActiveBoss;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.Numbers;

import java.time.Duration;
import java.util.List;

/**
 * The status line of a boss: alive with its health, the time until its next scheduled spawn, or waiting.
 */
public final class BossesMenuStatus {

    private BossesMenuStatus() {
    }

    public static String status(RexBosses plugin, BossDefinition definition) {
        List<ActiveBoss> alive = plugin.bosses().active(definition.id());
        MessageService messages = plugin.getConfigManager().messages();
        if (!alive.isEmpty()) {
            ActiveBoss boss = alive.get(0);
            return MessageService.fill(messages.raw("status-alive"), MessageService.vars(
                    "percent", Numbers.decimal(boss.percent()), "count", String.valueOf(alive.size())));
        }
        Duration until = plugin.schedules().untilNext(definition.id());
        if (until != null) {
            return MessageService.fill(messages.raw("status-next"), MessageService.vars("time", Durations.format(until)));
        }
        return messages.raw("status-idle");
    }
}
