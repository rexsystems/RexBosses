package me.rexsystems.rexBosses.util;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Region aware scheduling. Paper, Purpur and Folia all ship these schedulers, so one code path serves every server.
 */
public final class SchedulerUtils {

    private SchedulerUtils() {
    }

    public static void runSync(Plugin plugin, Runnable task) {
        if (plugin == null || task == null || !plugin.isEnabled()) {
            return;
        }
        Bukkit.getGlobalRegionScheduler().run(plugin, scheduledTask -> task.run());
    }

    public static void runSyncLater(Plugin plugin, Runnable task, long delayTicks) {
        if (plugin == null || task == null || !plugin.isEnabled()) {
            return;
        }
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, scheduledTask -> task.run(), Math.max(1L, delayTicks));
    }

    public static ScheduledTask runSyncRepeating(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        if (plugin == null || task == null) {
            return null;
        }
        return Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, scheduledTask -> task.run(),
                Math.max(1L, delayTicks), Math.max(1L, periodTicks));
    }

    public static void runAtLocation(Plugin plugin, Location location, Runnable task) {
        if (plugin == null || task == null || !plugin.isEnabled()) {
            return;
        }
        if (location == null || location.getWorld() == null) {
            runSync(plugin, task);
            return;
        }
        Bukkit.getRegionScheduler().run(plugin, location, scheduledTask -> task.run());
    }

    public static void runAtLocationLater(Plugin plugin, Location location, Runnable task, long delayTicks) {
        if (plugin == null || task == null || !plugin.isEnabled()) {
            return;
        }
        if (location == null || location.getWorld() == null) {
            runSyncLater(plugin, task, delayTicks);
            return;
        }
        Bukkit.getRegionScheduler().runDelayed(plugin, location, scheduledTask -> task.run(), Math.max(1L, delayTicks));
    }

    public static void runForPlayer(Plugin plugin, Player player, Runnable task) {
        if (player == null || task == null || plugin == null || !plugin.isEnabled()) {
            return;
        }
        player.getScheduler().run(plugin, scheduledTask -> task.run(), null);
    }

    public static void runForEntity(Plugin plugin, Entity entity, Runnable task) {
        if (entity == null || task == null || plugin == null || !plugin.isEnabled()) {
            return;
        }
        entity.getScheduler().run(plugin, scheduledTask -> task.run(), null);
    }

    public static void runForEntityLater(Plugin plugin, Entity entity, Runnable task, long delayTicks) {
        if (entity == null || task == null || plugin == null || !plugin.isEnabled()) {
            return;
        }
        entity.getScheduler().runDelayed(plugin, scheduledTask -> task.run(), null, Math.max(1L, delayTicks));
    }

    public static ScheduledTask runForEntityRepeating(Plugin plugin, Entity entity, Runnable task, Runnable retired,
                                                      long delayTicks, long periodTicks) {
        if (entity == null || task == null || plugin == null) {
            return null;
        }
        return entity.getScheduler().runAtFixedRate(plugin, scheduledTask -> task.run(), retired,
                Math.max(1L, delayTicks), Math.max(1L, periodTicks));
    }

    public static void runAsync(Plugin plugin, Runnable task) {
        if (plugin == null || task == null) {
            return;
        }
        Bukkit.getAsyncScheduler().runNow(plugin, scheduledTask -> task.run());
    }
}
