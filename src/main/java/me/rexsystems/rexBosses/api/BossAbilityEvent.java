package me.rexsystems.rexBosses.api;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired before a boss uses an ability. Cancel it to skip that cast.
 */
public final class BossAbilityEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String bossId;
    private final LivingEntity entity;
    private final String abilityId;
    private final String abilityType;
    private boolean cancelled;

    public BossAbilityEvent(String bossId, LivingEntity entity, String abilityId, String abilityType) {
        super(!org.bukkit.Bukkit.isPrimaryThread());
        this.bossId = bossId;
        this.entity = entity;
        this.abilityId = abilityId;
        this.abilityType = abilityType;
    }

    public String getBossId() {
        return bossId;
    }

    public LivingEntity getEntity() {
        return entity;
    }

    public String getAbilityId() {
        return abilityId;
    }

    public String getAbilityType() {
        return abilityType;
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
