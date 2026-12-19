package me.rexsystems.rexBosses.boss;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexBosses.api.BossSpawnEvent;
import me.rexsystems.rexBosses.arena.Arena;
import me.rexsystems.rexBosses.damage.DamageTracker;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Location;
import org.bukkit.entity.Mob;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One living boss. The boss's own region thread changes it; other threads only read the volatile fields.
 */
public final class ActiveBoss {

    private final UUID runId = UUID.randomUUID();
    private final BossDefinition definition;
    private final Mob entity;
    private final Location home;
    private final Arena arena;
    private final BossSpawnEvent.Cause cause;
    private final long spawnedAt = System.currentTimeMillis();
    private final DamageTracker damage = new DamageTracker();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Set<UUID> minions = ConcurrentHashMap.newKeySet();
    private final Set<UUID> barViewers = ConcurrentHashMap.newKeySet();
    private final double entityMax;
    private final Double baseSpeed;

    private volatile double health;
    private volatile int phase;
    private volatile boolean ended;
    private BossBar bar;
    private ScheduledTask task;
    private long ticks;
    private long nextAbilityTick;
    private long shieldUntil;
    private long emptySince = -1L;
    private boolean emptyHandled;
    private long lastRetarget;
    private long lastHitOnPlayer;
    private long lastHurtByPlayer = -1000L;
    private double phaseDamageMultiplier = 1D;
    private String lastBarName = "";
    private float lastBarProgress = -1F;

    public ActiveBoss(BossDefinition definition, Mob entity, Location home, Arena arena, BossSpawnEvent.Cause cause,
                      Double baseSpeed) {
        this.definition = definition;
        this.entity = entity;
        this.home = home.clone();
        this.arena = arena;
        this.cause = cause;
        this.health = definition.health();
        this.entityMax = HealthMath.entityMaxFor(definition.health());
        this.baseSpeed = baseSpeed;
    }

    public UUID runId() {
        return runId;
    }

    public BossDefinition definition() {
        return definition;
    }

    public String id() {
        return definition.id();
    }

    public Mob entity() {
        return entity;
    }

    public Location home() {
        return home.clone();
    }

    public Arena arena() {
        return arena;
    }

    public BossSpawnEvent.Cause cause() {
        return cause;
    }

    public long spawnedAt() {
        return spawnedAt;
    }

    public DamageTracker damage() {
        return damage;
    }

    public Set<UUID> minions() {
        return minions;
    }

    public Set<UUID> barViewers() {
        return barViewers;
    }

    public double health() {
        return health;
    }

    public void health(double value) {
        this.health = Math.max(0D, Math.min(definition.health(), value));
    }

    public double maxHealth() {
        return definition.health();
    }

    public double percent() {
        return HealthMath.percent(health, definition.health());
    }

    public double entityMax() {
        return entityMax;
    }

    public Double baseSpeed() {
        return baseSpeed;
    }

    public int phase() {
        return phase;
    }

    public void phase(int value) {
        this.phase = value;
    }

    public boolean ended() {
        return ended;
    }

    public void markEnded() {
        this.ended = true;
    }

    public BossBar bar() {
        return bar;
    }

    public void bar(BossBar value) {
        this.bar = value;
    }

    public ScheduledTask task() {
        return task;
    }

    public void task(ScheduledTask value) {
        this.task = value;
    }

    public long ticks() {
        return ticks;
    }

    public void advance(long amount) {
        ticks += amount;
    }

    public boolean ready(String abilityId) {
        Long until = cooldowns.get(abilityId);
        return until == null || ticks >= until;
    }

    public void cooldown(String abilityId, long durationTicks) {
        cooldowns.put(abilityId, ticks + durationTicks);
    }

    public long nextAbilityTick() {
        return nextAbilityTick;
    }

    public void nextAbilityTick(long value) {
        this.nextAbilityTick = value;
    }

    public boolean shielded() {
        return ticks < shieldUntil;
    }

    public void shield(long durationTicks) {
        shieldUntil = Math.max(shieldUntil, ticks + durationTicks);
    }

    public long emptySince() {
        return emptySince;
    }

    public void emptySince(long value) {
        this.emptySince = value;
    }

    public boolean emptyHandled() {
        return emptyHandled;
    }

    public void emptyHandled(boolean value) {
        this.emptyHandled = value;
    }

    public long lastRetarget() {
        return lastRetarget;
    }

    public void lastRetarget(long value) {
        this.lastRetarget = value;
    }

    public long lastHitOnPlayer() {
        return lastHitOnPlayer;
    }

    public void lastHitOnPlayer(long value) {
        this.lastHitOnPlayer = value;
    }

    public long lastHurtByPlayer() {
        return lastHurtByPlayer;
    }

    public void lastHurtByPlayer(long value) {
        this.lastHurtByPlayer = value;
    }

    public double phaseDamageMultiplier() {
        return phaseDamageMultiplier;
    }

    public void phaseDamageMultiplier(double value) {
        this.phaseDamageMultiplier = value;
    }

    public boolean barChanged(String name, float progress) {
        if (name.equals(lastBarName) && Math.abs(progress - lastBarProgress) < 0.001F) {
            return false;
        }
        lastBarName = name;
        lastBarProgress = progress;
        return true;
    }
}
