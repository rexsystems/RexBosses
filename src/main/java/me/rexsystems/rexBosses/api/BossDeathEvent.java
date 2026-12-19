package me.rexsystems.rexBosses.api;

import org.bukkit.Location;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Fired when a boss is killed, after rewards are worked out. Other plugins (quests, battle passes) can listen to it.
 */
public final class BossDeathEvent extends Event {

    public record Damager(int position, UUID player, String name, double damage, double percent) {
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final String bossId;
    private final Location location;
    private final List<Damager> ranking;
    private final UUID lastHit;
    private final long fightMillis;

    public BossDeathEvent(String bossId, Location location, List<Damager> ranking, UUID lastHit, long fightMillis) {
        super(!org.bukkit.Bukkit.isPrimaryThread());
        this.bossId = bossId;
        this.location = location;
        this.ranking = List.copyOf(ranking);
        this.lastHit = lastHit;
        this.fightMillis = fightMillis;
    }

    public String getBossId() {
        return bossId;
    }

    public Location getLocation() {
        return location.clone();
    }

    /**
     * Every player who hurt the boss, best first.
     */
    public List<Damager> getRanking() {
        return ranking;
    }

    public UUID getLastHit() {
        return lastHit;
    }

    public long getFightMillis() {
        return fightMillis;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
