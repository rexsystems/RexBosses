package me.rexsystems.rexBosses.schedule;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.api.BossSpawnEvent;
import me.rexsystems.rexBosses.arena.Arena;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spawns scheduled bosses and warns players before they arrive. Runs once a second on the global thread.
 */
public final class ScheduleManager {

    private final RexBosses plugin;
    private final Instant anchor = Instant.now();
    private final Map<String, Instant> next = new ConcurrentHashMap<>();
    private final Map<String, Set<Integer>> warned = new ConcurrentHashMap<>();

    public ScheduleManager(RexBosses plugin) {
        this.plugin = plugin;
    }

    /**
     * Works out the next spawn of every scheduled boss again, for example after a reload.
     */
    public void reset() {
        next.clear();
        warned.clear();
        Instant now = Instant.now();
        for (BossDefinition definition : plugin.getConfigManager().bosses().values()) {
            if (definition.schedule().enabled()) {
                Instant when = definition.schedule().schedule().next(now, anchor);
                if (when != null) {
                    next.put(definition.id(), when);
                }
            }
        }
    }

    public Instant next(String bossId) {
        return next.get(bossId);
    }

    public Duration untilNext(String bossId) {
        Instant when = next.get(bossId);
        return when == null ? null : Duration.between(Instant.now(), when);
    }

    public Map<String, Instant> all() {
        return Map.copyOf(next);
    }

    public void tick() {
        Instant now = Instant.now();
        for (Map.Entry<String, Instant> entry : next.entrySet()) {
            String id = entry.getKey();
            BossDefinition definition = plugin.getConfigManager().boss(id);
            if (definition == null || !definition.schedule().enabled()) {
                continue;
            }
            Instant when = entry.getValue();
            long secondsLeft = Duration.between(now, when).toSeconds();
            if (!now.isBefore(when)) {
                Instant following = definition.schedule().schedule().next(now.plusSeconds(1), anchor);
                if (following == null) {
                    next.remove(id);
                } else {
                    next.put(id, following);
                }
                warned.remove(id);
                fire(definition);
                continue;
            }
            Set<Integer> done = warned.computeIfAbsent(id, key -> new HashSet<>());
            for (int warning : definition.schedule().warnings()) {
                if (secondsLeft < warning && secondsLeft >= warning - 2 && done.add(warning)) {
                    warn(definition, Duration.ofSeconds(warning));
                    break;
                }
            }
        }
    }

    private void warn(BossDefinition definition, Duration left) {
        if (!enoughPlayers(definition) || (definition.schedule().skipIfAlive() && plugin.bosses().count(definition.id()) > 0)) {
            return;
        }
        Arena arena = plugin.arenas().get(definition.schedule().arena());
        Map<String, String> vars = MessageService.vars("name", definition.displayName(), "time", Durations.format(left),
                "arena", arena == null ? "?" : arena.name());
        Bukkit.getServer().sendMessage(plugin.getConfigManager().messages().component("schedule-warning", vars));
    }

    private boolean enoughPlayers(BossDefinition definition) {
        return Bukkit.getOnlinePlayers().size() >= definition.schedule().minPlayers();
    }

    /**
     * Spawns the boss now in its scheduled arena, unless the rules say to skip this time.
     */
    public void fire(BossDefinition definition) {
        if (!enoughPlayers(definition)) {
            Bukkit.getServer().sendMessage(plugin.getConfigManager().messages().component("schedule-skipped-players",
                    MessageService.vars("name", definition.displayName(), "min", String.valueOf(definition.schedule().minPlayers()))));
            return;
        }
        if (definition.schedule().skipIfAlive() && plugin.bosses().count(definition.id()) > 0) {
            return;
        }
        Arena arena = plugin.arenas().get(definition.schedule().arena());
        Location location = arena == null ? null : arena.location();
        if (location == null) {
            plugin.getLogger().warning("Scheduled boss " + definition.id() + " has no usable arena '"
                    + definition.schedule().arena() + "'. Make it with /boss arena create " + definition.schedule().arena());
            return;
        }
        plugin.bosses().spawn(definition, location, arena, BossSpawnEvent.Cause.SCHEDULE, result -> {
            if (!result.ok()) {
                plugin.getLogger().warning("Scheduled spawn of " + definition.id() + " failed: " + result.error());
            }
        });
    }

    public static boolean online(Player player) {
        return player != null && player.isOnline();
    }
}
