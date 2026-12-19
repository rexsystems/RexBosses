package me.rexsystems.rexBosses.boss;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.ability.AbilityRunner;
import me.rexsystems.rexBosses.ability.AbilitySpec;
import me.rexsystems.rexBosses.api.BossAbilityEvent;
import me.rexsystems.rexBosses.api.BossPhaseChangeEvent;
import me.rexsystems.rexBosses.api.BossSpawnEvent;
import me.rexsystems.rexBosses.arena.Arena;
import me.rexsystems.rexBosses.config.Settings;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.Numbers;
import me.rexsystems.rexBosses.util.Registries;
import me.rexsystems.rexBosses.util.SchedulerUtils;
import me.rexsystems.rexBosses.util.TextParser;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Spawns bosses, runs their brain every few ticks, applies damage to their health pool and cleans them up.
 */
public final class BossManager {

    public enum EndReason {
        KILLED, DESPAWNED, TIMEOUT, ADMIN, SHUTDOWN, REMOVED
    }

    private final RexBosses plugin;
    private final NamespacedKey bossKey;
    private final NamespacedKey runKey;
    private final NamespacedKey minionKey;
    private final NamespacedKey projectileKey;
    private final Map<UUID, ActiveBoss> byEntity = new ConcurrentHashMap<>();
    private final Map<UUID, ActiveBoss> byRun = new ConcurrentHashMap<>();
    private final Map<UUID, ActiveBoss> minionOwners = new ConcurrentHashMap<>();
    private final Map<UUID, Entity> minionEntities = new ConcurrentHashMap<>();
    private final AbilityRunner abilities;

    public BossManager(RexBosses plugin) {
        this.plugin = plugin;
        this.bossKey = new NamespacedKey(plugin, "boss");
        this.runKey = new NamespacedKey(plugin, "run");
        this.minionKey = new NamespacedKey(plugin, "minion");
        this.projectileKey = new NamespacedKey(plugin, "projectile");
        this.abilities = new AbilityRunner(plugin, this);
    }

    private Settings settings() {
        return plugin.getConfigManager().settings();
    }

    private MessageService messages() {
        return plugin.getConfigManager().messages();
    }

    public NamespacedKey projectileKey() {
        return projectileKey;
    }

    public AbilityRunner abilities() {
        return abilities;
    }

    // ----------------------------------------------------------------- lookups

    public ActiveBoss byEntity(Entity entity) {
        return entity == null ? null : byEntity.get(entity.getUniqueId());
    }

    public ActiveBoss byRun(UUID runId) {
        return runId == null ? null : byRun.get(runId);
    }

    public ActiveBoss minionOwner(Entity entity) {
        return entity == null ? null : minionOwners.get(entity.getUniqueId());
    }

    public boolean isMinion(Entity entity) {
        return entity != null && (minionOwners.containsKey(entity.getUniqueId())
                || entity.getPersistentDataContainer().has(minionKey, PersistentDataType.STRING));
    }

    public boolean isBossEntity(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(bossKey, PersistentDataType.STRING);
    }

    /**
     * Boss that owns a projectile, or null.
     */
    public ActiveBoss projectileOwner(Entity projectile) {
        if (projectile == null) {
            return null;
        }
        String run = projectile.getPersistentDataContainer().get(projectileKey, PersistentDataType.STRING);
        if (run == null) {
            return null;
        }
        try {
            return byRun.get(UUID.fromString(run));
        } catch (IllegalArgumentException failure) {
            return null;
        }
    }

    public Collection<ActiveBoss> active() {
        return Collections.unmodifiableCollection(byRun.values());
    }

    public List<ActiveBoss> active(String id) {
        List<ActiveBoss> result = new ArrayList<>();
        for (ActiveBoss boss : byRun.values()) {
            if (boss.id().equals(id) && !boss.ended()) {
                result.add(boss);
            }
        }
        result.sort(Comparator.comparingLong(ActiveBoss::spawnedAt));
        return result;
    }

    public int count(String id) {
        return active(id).size();
    }

    // ----------------------------------------------------------------- spawning

    /**
     * Spawns a boss on the location's own thread, loading the chunk first. {@code result} gets the boss, or a
     * message key explaining why it failed.
     */
    public void spawn(BossDefinition definition, Location location, Arena arena, BossSpawnEvent.Cause cause,
                      Consumer<SpawnResult> result) {
        World world = location.getWorld();
        if (world == null) {
            result.accept(SpawnResult.fail("spawn-failed-world"));
            return;
        }
        world.getChunkAtAsync(location).thenAccept(chunk -> SchedulerUtils.runAtLocation(plugin, location,
                () -> result.accept(spawnNow(definition, location, arena, cause))));
    }

    public record SpawnResult(ActiveBoss boss, String error) {
        static SpawnResult fail(String error) {
            return new SpawnResult(null, error);
        }

        public boolean ok() {
            return boss != null;
        }
    }

    private SpawnResult spawnNow(BossDefinition definition, Location location, Arena arena, BossSpawnEvent.Cause cause) {
        if (!plugin.isEnabled()) {
            return SpawnResult.fail("spawn-failed");
        }
        if (count(definition.id()) >= definition.spawn().maxAlive()) {
            return SpawnResult.fail("spawn-limit");
        }
        if (byRun.size() >= settings().maxActive()) {
            return SpawnResult.fail("spawn-global-limit");
        }
        BossSpawnEvent event = new BossSpawnEvent(definition.id(), location, cause);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return SpawnResult.fail("spawn-cancelled");
        }
        Class<? extends Entity> type = definition.type().getEntityClass();
        if (type == null) {
            return SpawnResult.fail("spawn-failed");
        }
        Consumer<Entity> prepare = entity -> prepare(definition, entity);
        Entity spawned;
        try {
            spawned = location.getWorld().spawn(location, type, prepare);
        } catch (RuntimeException failure) {
            plugin.getLogger().warning("Could not spawn boss " + definition.id() + ": " + failure.getMessage());
            return SpawnResult.fail("spawn-failed");
        }
        if (!(spawned instanceof Mob mob) || !spawned.isValid()) {
            if (spawned != null && spawned.isValid()) {
                spawned.remove();
            }
            return SpawnResult.fail("spawn-blocked");
        }
        AttributeInstance speed = attribute(mob, Registries.movementSpeed());
        ActiveBoss boss = new ActiveBoss(definition, mob, location, arena, cause, speed == null ? null : speed.getBaseValue());
        mob.getPersistentDataContainer().set(runKey, PersistentDataType.STRING, boss.runId().toString());
        byEntity.put(mob.getUniqueId(), boss);
        byRun.put(boss.runId(), boss);

        try {
            location.getWorld().addPluginChunkTicket(location.getBlockX() >> 4, location.getBlockZ() >> 4, plugin);
        } catch (Throwable ignored) {
            // Some forks refuse tickets; the leash still keeps the boss close.
        }

        if (definition.bar().enabled()) {
            boss.bar(BossBar.bossBar(Component.empty(), 1F, definition.bar().color(), definition.bar().overlay()));
        }
        boss.shield(definition.spawn().spawnShieldTicks());
        long period = settings().tickRate();
        ScheduledTask task = SchedulerUtils.runForEntityRepeating(plugin, mob, () -> tick(boss, period),
                () -> SchedulerUtils.runSync(plugin, () -> end(boss, EndReason.REMOVED)), 1L, period);
        boss.task(task);

        if (definition.spawn().lightningOnSpawn()) {
            location.getWorld().strikeLightningEffect(location);
        }
        definition.spawn().spawnSound().play(location);
        announceSpawn(boss);
        runCommands(definition.spawn().spawnCommands(), placeholders(boss), null);
        return new SpawnResult(boss, null);
    }

    private void prepare(BossDefinition definition, Entity raw) {
        if (!(raw instanceof Mob mob)) {
            return;
        }
        PersistentDataContainer data = mob.getPersistentDataContainer();
        data.set(bossKey, PersistentDataType.STRING, definition.id());
        mob.customName(TextParser.parse(definition.displayName()));
        mob.setCustomNameVisible(definition.stats().nameVisible());
        mob.setRemoveWhenFarAway(false);
        mob.setPersistent(false);
        mob.setCanPickupItems(false);
        mob.setGlowing(definition.stats().glowing());
        mob.setSilent(definition.stats().silent());
        if (mob instanceof Ageable ageable) {
            if (definition.stats().baby()) {
                ageable.setBaby();
            } else {
                ageable.setAdult();
            }
        }
        double entityMax = HealthMath.entityMaxFor(definition.health());
        setBase(mob, Registries.maxHealth(), entityMax);
        mob.setHealth(entityMax);
        BossDefinition.Stats stats = definition.stats();
        if (stats.attackDamage() != null) {
            setBase(mob, Registries.attackDamage(), stats.attackDamage());
        }
        if (stats.armor() != null) {
            setBase(mob, Registries.armor(), stats.armor());
        }
        if (stats.armorToughness() != null) {
            setBase(mob, Registries.armorToughness(), stats.armorToughness());
        }
        if (stats.speed() != null) {
            setBase(mob, Registries.movementSpeed(), stats.speed());
        }
        if (stats.knockbackResistance() != null) {
            setBase(mob, Registries.knockbackResistance(), Numbers.clamp(stats.knockbackResistance(), 0D, 1D));
        }
        if (stats.followRange() != null) {
            setBase(mob, Registries.followRange(), stats.followRange());
        }
        if (stats.scale() != null) {
            setBase(mob, Registries.scale(), Numbers.clamp(stats.scale(), 0.0625D, 16D));
        }
        if (!definition.equipment().isEmpty() && mob.getEquipment() != null) {
            mob.getEquipment().clear();
        }
        EquipmentSet.clearDropChances(mob);
        definition.equipment().apply(mob);
        for (EffectSpec effect : definition.effects()) {
            mob.addPotionEffect(new PotionEffect(effect.type(), PotionEffect.INFINITE_DURATION, effect.amplifier(), false, false, true));
        }
    }

    static AttributeInstance attribute(LivingEntity entity, Attribute attribute) {
        if (attribute == null) {
            return null;
        }
        try {
            return entity.getAttribute(attribute);
        } catch (RuntimeException failure) {
            return null;
        }
    }

    static void setBase(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = attribute(entity, attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    // ----------------------------------------------------------------- brain

    private void tick(ActiveBoss boss, long period) {
        if (boss.ended()) {
            return;
        }
        Mob mob = boss.entity();
        if (!mob.isValid()) {
            return;
        }
        boss.advance(period);
        BossDefinition definition = boss.definition();
        Location location = mob.getLocation();
        World world = location.getWorld();

        List<Player> nearby = new ArrayList<>(world.getNearbyPlayers(location, definition.bar().range()));
        updateBar(boss, nearby);

        List<Player> fighters = fighters(boss, nearby);
        if (fighters.isEmpty()) {
            if (boss.emptySince() < 0) {
                boss.emptySince(boss.ticks());
            }
            long timeout = definition.spawn().emptyTimeoutTicks();
            if (timeout > 0 && !boss.emptyHandled() && boss.ticks() - boss.emptySince() >= timeout) {
                boss.emptyHandled(true);
                switch (definition.spawn().emptyAction()) {
                    case HEAL -> resetFight(boss);
                    case DESPAWN -> {
                        broadcastNear(boss, "boss-despawned-empty", placeholders(boss));
                        SchedulerUtils.runSync(plugin, () -> end(boss, EndReason.DESPAWNED));
                        return;
                    }
                    default -> {
                    }
                }
            }
        } else {
            boss.emptySince(-1L);
            boss.emptyHandled(false);
        }

        long despawnAfter = definition.spawn().despawnAfterTicks();
        if (despawnAfter > 0 && boss.ticks() >= despawnAfter) {
            broadcastNear(boss, "boss-despawned-timeout", placeholders(boss));
            SchedulerUtils.runSync(plugin, () -> end(boss, EndReason.TIMEOUT));
            return;
        }

        double leash = boss.arena() != null ? Math.max(definition.spawn().leashRadius(), boss.arena().radius())
                : definition.spawn().leashRadius();
        Location home = boss.home();
        if (leash > 0 && (home.getWorld() != world || home.distanceSquared(location) > leash * leash)) {
            mob.setTarget(null);
            mob.teleportAsync(home);
            if (definition.spawn().leashHeal()) {
                resetFight(boss);
            }
            return;
        }

        if (boss.shielded() && boss.ticks() % 10 < period) {
            abilities.shieldParticles(boss);
        }

        retarget(boss, fighters);
        antiCheese(boss, fighters);

        if (!fighters.isEmpty() && boss.ticks() >= boss.nextAbilityTick()) {
            castAbility(boss, fighters);
        }
    }

    private List<Player> fighters(ActiveBoss boss, List<Player> nearby) {
        List<Player> fighters = new ArrayList<>();
        Location location = boss.entity().getLocation();
        double range = boss.arena() != null ? boss.arena().radius() + 4D : Math.max(24D, boss.definition().bar().range());
        for (Player player : nearby) {
            if (!targetable(player)) {
                continue;
            }
            if (boss.arena() != null ? boss.arena().contains(player.getLocation())
                    : player.getLocation().distanceSquared(location) <= range * range) {
                fighters.add(player);
            }
        }
        return fighters;
    }

    public static boolean targetable(Player player) {
        if (player == null || !player.isValid() || player.isDead()) {
            return false;
        }
        GameMode mode = player.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
            return false;
        }
        for (MetadataValue value : player.getMetadata("vanished")) {
            if (value.asBoolean()) {
                return false;
            }
        }
        return true;
    }

    private void updateBar(ActiveBoss boss, List<Player> nearby) {
        BossBar bar = boss.bar();
        if (bar == null) {
            return;
        }
        Map<String, String> vars = placeholders(boss);
        String text = MessageService.fill(boss.definition().bar().text(), vars);
        float progress = (float) Numbers.clamp(boss.health() / boss.maxHealth(), 0D, 1D);
        if (boss.barChanged(text, progress)) {
            bar.name(TextParser.parse(text));
            bar.progress(progress);
        }
        List<UUID> seen = new ArrayList<>(nearby.size());
        for (Player player : nearby) {
            seen.add(player.getUniqueId());
            if (boss.barViewers().add(player.getUniqueId())) {
                player.showBossBar(bar);
            }
        }
        for (UUID viewer : new ArrayList<>(boss.barViewers())) {
            if (!seen.contains(viewer)) {
                boss.barViewers().remove(viewer);
                Player player = Bukkit.getPlayer(viewer);
                if (player != null) {
                    player.hideBossBar(bar);
                }
            }
        }
    }

    private void retarget(ActiveBoss boss, List<Player> fighters) {
        BossDefinition.Aggro aggro = boss.definition().aggro();
        Mob mob = boss.entity();
        LivingEntity current = mob.getTarget();
        boolean currentBad = current == null || !current.isValid() || current.isDead()
                || (current instanceof Player player && (!targetable(player) || !fighters.contains(player)));
        if (fighters.isEmpty()) {
            if (current instanceof Player && currentBad) {
                mob.setTarget(null);
            }
            return;
        }
        if (aggro.mode() == BossDefinition.AggroMode.VANILLA && !currentBad) {
            return;
        }
        if (!currentBad && boss.ticks() - boss.lastRetarget() < aggro.retargetTicks()) {
            return;
        }
        boss.lastRetarget(boss.ticks());
        Player choice = switch (aggro.mode()) {
            case TOP_DAMAGE -> fighters.stream()
                    .max(Comparator.comparingDouble(player -> boss.damage().damageOf(player.getUniqueId())))
                    .orElse(null);
            case RANDOM -> fighters.get(ThreadLocalRandom.current().nextInt(fighters.size()));
            default -> nearest(mob.getLocation(), fighters);
        };
        if (choice != null && choice != current) {
            mob.setTarget(choice);
        }
    }

    static Player nearest(Location location, List<Player> players) {
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player player : players) {
            double distance = player.getLocation().distanceSquared(location);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = player;
            }
        }
        return best;
    }

    /**
     * Stops players from hitting the boss from a spot it can't reach (pillars, holes, boats) forever.
     */
    private void antiCheese(ActiveBoss boss, List<Player> fighters) {
        Settings settings = settings();
        if (!settings.antiCheese() || fighters.isEmpty()) {
            return;
        }
        long now = boss.ticks();
        boolean beingHit = now - boss.lastHurtByPlayer() <= 60L;
        if (!beingHit || now - boss.lastHitOnPlayer() < settings.stuckTicks()) {
            return;
        }
        Mob mob = boss.entity();
        Player target = mob.getTarget() instanceof Player player && fighters.contains(player) ? player
                : nearest(mob.getLocation(), fighters);
        if (target == null || target.getLocation().distanceSquared(mob.getLocation()) < 9D) {
            return;
        }
        boss.lastHitOnPlayer(now);
        if ("PULL".equals(settings.antiCheeseAction())) {
            abilities.pullToBoss(boss, target);
        } else {
            abilities.teleportNear(boss, target.getLocation());
        }
    }

    private void castAbility(ActiveBoss boss, List<Player> fighters) {
        List<AbilitySpec> options = new ArrayList<>(boss.definition().abilities());
        if (options.isEmpty()) {
            return;
        }
        Collections.shuffle(options);
        double percent = boss.percent();
        for (AbilitySpec ability : options) {
            if (!ability.activeIn(boss.phase()) || !boss.ready(ability.id())) {
                continue;
            }
            if (percent < ability.minHealth() || percent > ability.maxHealth()) {
                continue;
            }
            if (ability.chance() < 100D && ThreadLocalRandom.current().nextDouble(100D) >= ability.chance()) {
                boss.cooldown(ability.id(), Math.max(20L, ability.cooldownTicks() / 4));
                continue;
            }
            if (!abilities.usable(boss, ability, fighters)) {
                continue;
            }
            BossAbilityEvent event = new BossAbilityEvent(boss.id(), boss.entity(), ability.id(), ability.type().name());
            Bukkit.getPluginManager().callEvent(event);
            boss.cooldown(ability.id(), ability.cooldownTicks());
            boss.nextAbilityTick(boss.ticks() + boss.definition().abilityIntervalTicks());
            if (!event.isCancelled()) {
                abilities.cast(boss, ability, fighters);
            }
            return;
        }
    }

    // ----------------------------------------------------------------- health

    /**
     * Moves the hit from the entity's real health onto the boss's health pool. Called from the damage listener on
     * the boss's thread.
     *
     * @return damage that came off the pool
     */
    @SuppressWarnings("deprecation")
    public double applyDamage(ActiveBoss boss, EntityDamageEvent event, Player attacker) {
        double dealt = event.getFinalDamage();
        double cap = boss.definition().stats().maxDamagePerHit();
        if (cap > 0D) {
            dealt = Math.min(dealt, cap);
        }
        if (!(dealt > 0D)) {
            return 0D;
        }
        double before = boss.health();
        double applied = Math.min(dealt, before);
        boss.health(before - applied);
        if (attacker != null) {
            if (boss.ticks() - boss.lastHurtByPlayer() > 100L) {
                // A new engagement: give the boss a fair chance to reach its attackers before anti-cheese steps in.
                boss.lastHitOnPlayer(boss.ticks());
            }
            boss.lastHurtByPlayer(boss.ticks());
            if (!(settings().ignoreCreative() && attacker.getGameMode() == GameMode.CREATIVE)) {
                boss.damage().record(attacker.getUniqueId(), attacker.getName(), applied, System.currentTimeMillis());
            }
        }

        Mob mob = boss.entity();
        double current = mob.getHealth();
        double wanted;
        if (boss.health() <= 0D) {
            wanted = current + 1000D;
        } else {
            wanted = Math.max(0D, current - HealthMath.entityHealthFor(boss.health(), boss.maxHealth(), boss.entityMax()));
        }
        for (EntityDamageEvent.DamageModifier modifier : EntityDamageEvent.DamageModifier.values()) {
            if (modifier != EntityDamageEvent.DamageModifier.BASE && event.isApplicable(modifier)) {
                event.setDamage(modifier, 0D);
            }
        }
        event.setDamage(EntityDamageEvent.DamageModifier.BASE, wanted);

        if (boss.health() > 0D) {
            checkPhase(boss);
        }
        return applied;
    }

    public void heal(ActiveBoss boss, double amount) {
        if (amount <= 0D || boss.ended()) {
            return;
        }
        boss.health(boss.health() + amount);
        syncHealth(boss);
    }

    private void syncHealth(ActiveBoss boss) {
        Mob mob = boss.entity();
        if (mob.isValid() && !mob.isDead()) {
            mob.setHealth(Math.max(0.5D, HealthMath.entityHealthFor(boss.health(), boss.maxHealth(), boss.entityMax())));
        }
    }

    /**
     * Full health, phase one, damage list cleared. Used when everyone left or the boss was dragged too far.
     */
    public void resetFight(ActiveBoss boss) {
        boss.health(boss.maxHealth());
        boss.damage().clear();
        if (boss.phase() != 0) {
            boss.phase(0);
            boss.phaseDamageMultiplier(1D);
            if (boss.baseSpeed() != null) {
                setBase(boss.entity(), Registries.movementSpeed(), boss.baseSpeed());
            }
            if (boss.bar() != null) {
                boss.bar().color(boss.definition().bar().color());
            }
        }
        syncHealth(boss);
    }

    private void checkPhase(ActiveBoss boss) {
        int target = HealthMath.phaseFor(boss.percent(), boss.definition().thresholds());
        if (target <= boss.phase()) {
            return;
        }
        int from = boss.phase();
        boss.phase(target);
        PhaseSpec phase = boss.definition().phase(target);
        if (phase == null) {
            return;
        }
        Bukkit.getPluginManager().callEvent(new BossPhaseChangeEvent(boss.id(), boss.entity(), from, target));
        enterPhase(boss, phase);
    }

    private void enterPhase(ActiveBoss boss, PhaseSpec phase) {
        Mob mob = boss.entity();
        Map<String, String> vars = placeholders(boss);
        vars.put("phase_name", phase.name());
        List<Player> nearby = new ArrayList<>(mob.getWorld().getNearbyPlayers(mob.getLocation(), boss.definition().bar().range()));
        for (Player player : nearby) {
            for (String line : phase.messages()) {
                player.sendMessage(MessageService.format(line, vars));
            }
            if (!phase.title().isEmpty() || !phase.subtitle().isEmpty()) {
                player.showTitle(MessageService.title(phase.title(), phase.subtitle(), vars, 5, 40, 10));
            }
        }
        phase.sound().play(mob.getLocation());
        if (phase.barColor() != null && boss.bar() != null) {
            boss.bar().color(phase.barColor());
        }
        for (EffectSpec effect : phase.effects()) {
            mob.addPotionEffect(new PotionEffect(effect.type(), effect.durationTicks(), effect.amplifier(), false, true, true));
        }
        if (boss.baseSpeed() != null && phase.speedMultiplier() != 1D) {
            setBase(mob, Registries.movementSpeed(), boss.baseSpeed() * phase.speedMultiplier());
        }
        boss.phaseDamageMultiplier(phase.damageMultiplier());
        if (phase.shieldTicks() > 0) {
            boss.shield(phase.shieldTicks());
        }
        if (phase.heal() != null && !phase.heal().isBlank()) {
            heal(boss, HealthMath.amount(phase.heal(), boss.maxHealth()));
        }
        if (phase.summon() != null) {
            abilities.summon(boss, phase.summon(), phase.summonCount(), 4D, 50);
        }
        runCommands(phase.commands(), vars, null);
    }

    // ----------------------------------------------------------------- minions

    public void registerMinion(ActiveBoss boss, LivingEntity minion) {
        minion.getPersistentDataContainer().set(minionKey, PersistentDataType.STRING, boss.runId().toString());
        boss.minions().add(minion.getUniqueId());
        minionOwners.put(minion.getUniqueId(), boss);
        minionEntities.put(minion.getUniqueId(), minion);
    }

    public void minionGone(Entity minion) {
        minionEntities.remove(minion.getUniqueId());
        ActiveBoss boss = minionOwners.remove(minion.getUniqueId());
        if (boss != null) {
            boss.minions().remove(minion.getUniqueId());
        }
    }

    // ----------------------------------------------------------------- ending

    /**
     * Cleans up a boss. Safe to call more than once and from any thread.
     */
    public void end(ActiveBoss boss, EndReason reason) {
        if (boss == null) {
            return;
        }
        synchronized (boss) {
            if (byRun.remove(boss.runId()) == null) {
                return;
            }
            boss.markEnded();
        }
        byEntity.remove(boss.entity().getUniqueId());
        ScheduledTask task = boss.task();
        if (task != null) {
            task.cancel();
        }
        BossBar bar = boss.bar();
        if (bar != null) {
            for (UUID viewer : boss.barViewers()) {
                Player player = Bukkit.getPlayer(viewer);
                if (player != null) {
                    player.hideBossBar(bar);
                }
            }
            boss.barViewers().clear();
        }
        for (UUID minionId : new ArrayList<>(boss.minions())) {
            minionOwners.remove(minionId);
            Entity minion = minionEntities.remove(minionId);
            if (minion == null) {
                continue;
            }
            if (plugin.isEnabled()) {
                SchedulerUtils.runForEntity(plugin, minion, minion::remove);
            } else {
                try {
                    minion.remove();
                } catch (Throwable ignored) {
                    // Not saved to disk anyway.
                }
            }
        }
        boss.minions().clear();
        Location home = boss.home();
        if (home.getWorld() != null && plugin.isEnabled()) {
            SchedulerUtils.runAtLocation(plugin, home, () -> {
                try {
                    if (!hasBossNear(home)) {
                        home.getWorld().removePluginChunkTicket(home.getBlockX() >> 4, home.getBlockZ() >> 4, plugin);
                    }
                } catch (Throwable ignored) {
                    // Nothing to remove.
                }
            });
        }
        if (reason != EndReason.KILLED && reason != EndReason.REMOVED) {
            Mob mob = boss.entity();
            if (reason == EndReason.SHUTDOWN || !plugin.isEnabled()) {
                try {
                    mob.remove();
                } catch (Throwable ignored) {
                    // Wrong thread on shutdown; the entity is not saved anyway.
                }
            } else {
                SchedulerUtils.runForEntity(plugin, mob, mob::remove);
            }
        }
    }

    private boolean hasBossNear(Location home) {
        for (ActiveBoss other : byRun.values()) {
            Location otherHome = other.home();
            if (otherHome.getWorld() == home.getWorld() && (otherHome.getBlockX() >> 4) == (home.getBlockX() >> 4)
                    && (otherHome.getBlockZ() >> 4) == (home.getBlockZ() >> 4)) {
                return true;
            }
        }
        return false;
    }

    public void endAll(EndReason reason) {
        for (ActiveBoss boss : new ArrayList<>(byRun.values())) {
            end(boss, reason);
        }
    }

    /**
     * Removes boss and minion entities left over from a crash or a plugin that saved them.
     */
    public void sweep(Collection<? extends Entity> entities) {
        for (Entity entity : entities) {
            PersistentDataContainer data = entity.getPersistentDataContainer();
            if (data.has(bossKey, PersistentDataType.STRING) && !byEntity.containsKey(entity.getUniqueId())) {
                SchedulerUtils.runForEntity(plugin, entity, entity::remove);
            } else if (data.has(minionKey, PersistentDataType.STRING) && !minionOwners.containsKey(entity.getUniqueId())) {
                SchedulerUtils.runForEntity(plugin, entity, entity::remove);
            }
        }
    }

    // ----------------------------------------------------------------- text

    public Map<String, String> placeholders(ActiveBoss boss) {
        Map<String, String> vars = new java.util.HashMap<>();
        BossDefinition definition = boss.definition();
        vars.put("name", definition.displayName());
        vars.put("boss_name", definition.displayName());
        vars.put("id", definition.id());
        vars.put("health", Numbers.whole(Math.ceil(boss.health())));
        vars.put("max_health", Numbers.whole(boss.maxHealth()));
        vars.put("percent", Numbers.decimal(boss.percent()));
        vars.put("phase", String.valueOf(boss.phase() + 1));
        Location location = boss.entity().isValid() ? boss.entity().getLocation() : boss.home();
        vars.put("world", location.getWorld() == null ? "?" : location.getWorld().getName());
        vars.put("x", String.valueOf(location.getBlockX()));
        vars.put("y", String.valueOf(location.getBlockY()));
        vars.put("z", String.valueOf(location.getBlockZ()));
        vars.put("arena", boss.arena() == null ? "-" : boss.arena().name());
        return vars;
    }

    private void announceSpawn(ActiveBoss boss) {
        if (!boss.definition().spawn().announce()) {
            return;
        }
        Map<String, String> vars = placeholders(boss);
        List<String> custom = boss.definition().spawn().spawnMessage();
        if (custom.isEmpty()) {
            broadcast(boss, "boss-spawned", vars);
        } else {
            broadcastLines(boss, custom, vars);
        }
    }

    public void broadcast(ActiveBoss boss, String key, Map<String, String> vars) {
        Component message = messages().component(key, vars);
        for (Player player : audience(boss)) {
            player.sendMessage(message);
        }
        if (settings().announceRange() < 0) {
            Bukkit.getConsoleSender().sendMessage(message);
        }
    }

    public void broadcastLines(ActiveBoss boss, List<String> lines, Map<String, String> vars) {
        List<Component> parts = new ArrayList<>();
        for (String line : lines) {
            parts.add(MessageService.format(line, vars));
        }
        Component message = Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), parts);
        for (Player player : audience(boss)) {
            player.sendMessage(message);
        }
        if (settings().announceRange() < 0) {
            Bukkit.getConsoleSender().sendMessage(message);
        }
    }

    private void broadcastNear(ActiveBoss boss, String key, Map<String, String> vars) {
        Component message = messages().component(key, vars);
        for (Player player : boss.entity().getWorld().getNearbyPlayers(boss.entity().getLocation(), boss.definition().bar().range())) {
            player.sendMessage(message);
        }
    }

    /**
     * Who hears announcements: everyone online, or players near the boss when {@code announce-range} is set.
     */
    public Collection<? extends Player> audience(ActiveBoss boss) {
        double range = settings().announceRange();
        if (range < 0) {
            return Bukkit.getOnlinePlayers();
        }
        Location location = boss.home();
        List<Player> result = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getWorld() == location.getWorld() && player.getLocation().distanceSquared(location) <= range * range) {
                result.add(player);
            }
        }
        return result;
    }

    /**
     * Runs console commands on the global thread. {@code player} fills %placeholders% when PlaceholderAPI is there.
     */
    public void runCommands(List<String> commands, Map<String, String> vars, Player player) {
        if (commands == null || commands.isEmpty()) {
            return;
        }
        List<String> filled = new ArrayList<>(commands.size());
        for (String command : commands) {
            String line = TextParser.applyRaw(command, vars);
            if (player != null) {
                line = me.rexsystems.rexBosses.hook.PapiBridge.apply(player, line);
            }
            line = line.startsWith("/") ? line.substring(1) : line;
            filled.add(line);
        }
        SchedulerUtils.runSync(plugin, () -> {
            for (String line : filled) {
                try {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line);
                } catch (RuntimeException failure) {
                    plugin.getLogger().warning("Command failed: /" + line + " (" + failure.getMessage() + ")");
                }
            }
        });
    }
}
