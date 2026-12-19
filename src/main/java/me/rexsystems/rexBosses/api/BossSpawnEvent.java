package me.rexsystems.rexBosses.api;

import org.bukkit.Location;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired before a boss spawns. Cancel it to stop the spawn.
 */
public final class BossSpawnEvent extends Event implements Cancellable {

    public enum Cause {
        COMMAND, EGG, SCHEDULE, API
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final String bossId;
    private final Location location;
    private final Cause cause;
    private boolean cancelled;

    public BossSpawnEvent(String bossId, Location location, Cause cause) {
        super(!org.bukkit.Bukkit.isPrimaryThread());
        this.bossId = bossId;
        this.location = location;
        this.cause = cause;
    }

    public String getBossId() {
        return bossId;
    }

    public Location getLocation() {
        return location.clone();
    }

    public Cause getCause() {
        return cause;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
