package me.rexsystems.rexBosses.api;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when a boss enters a new phase.
 */
public final class BossPhaseChangeEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String bossId;
    private final LivingEntity entity;
    private final int from;
    private final int to;

    public BossPhaseChangeEvent(String bossId, LivingEntity entity, int from, int to) {
        super(!org.bukkit.Bukkit.isPrimaryThread());
        this.bossId = bossId;
        this.entity = entity;
        this.from = from;
        this.to = to;
    }

    public String getBossId() {
        return bossId;
    }

    public LivingEntity getEntity() {
        return entity;
    }

    public int getFrom() {
        return from;
    }

    public int getTo() {
        return to;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
