package me.rexsystems.rexBosses.ability;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.boss.ActiveBoss;
import me.rexsystems.rexBosses.boss.BossManager;
import me.rexsystems.rexBosses.boss.EffectSpec;
import me.rexsystems.rexBosses.boss.HealthMath;
import me.rexsystems.rexBosses.boss.MinionSpec;
import me.rexsystems.rexBosses.util.Effects;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.Registries;
import me.rexsystems.rexBosses.util.SchedulerUtils;
import me.rexsystems.rexBosses.util.TextParser;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.DragonFireball;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.LlamaSpit;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ShulkerBullet;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Trident;
import org.bukkit.entity.WindCharge;
import org.bukkit.entity.WitherSkull;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Carries out abilities. Attacks that land somewhere show a warning circle first, so players who pay attention can
 * dodge them. Effects that come later run on the boss's own scheduler and stop if the boss dies.
 */
public final class AbilityRunner {

    private static final ThreadLocal<Boolean> CASTING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final RexBosses plugin;
    private final BossManager manager;
    private final NamespacedKey damageKey;
    private final Effects.ParticleSpec shieldParticle;
    private final Effects.ParticleSpec teleportParticle;

    public AbilityRunner(RexBosses plugin, BossManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        this.damageKey = new NamespacedKey(plugin, "projectile_damage");
        this.shieldParticle = Effects.ParticleSpec.parse("END_ROD", null, 1F, 1, 0, 0);
        this.teleportParticle = Effects.ParticleSpec.parse("PORTAL", null, 1F, 40, 0.6, 0.4);
    }

    /**
     * True while an ability is dealing its own damage, so the boss damage multiplier isn't applied on top.
     */
    public static boolean casting() {
        return CASTING.get();
    }

    public NamespacedKey damageKey() {
        return damageKey;
    }

    // ----------------------------------------------------------------- selection

    public boolean usable(ActiveBoss boss, AbilitySpec ability, List<Player> fighters) {
        return switch (ability.type()) {
            case HEAL -> boss.health() < boss.maxHealth() * 0.999D;
            case SHIELD -> !boss.shielded();
            case BUFF -> true;
            case SUMMON -> boss.minions().size() < ability.maxMinions();
            case SHOCKWAVE, EXPLOSION, PULL -> !inRange(boss, fighters, ability.range()).isEmpty();
            default -> !targets(boss, ability, fighters).isEmpty();
        };
    }

    private List<Player> inRange(ActiveBoss boss, List<Player> fighters, double range) {
        Location center = boss.entity().getLocation();
        List<Player> result = new ArrayList<>();
        for (Player player : fighters) {
            if (player.getWorld() == center.getWorld() && player.getLocation().distanceSquared(center) <= range * range) {
                result.add(player);
            }
        }
        return result;
    }

    List<Player> targets(ActiveBoss boss, AbilitySpec ability, List<Player> fighters) {
        List<Player> candidates = inRange(boss, fighters, ability.range());
        if (candidates.isEmpty()) {
            return candidates;
        }
        Location center = boss.entity().getLocation();
        switch (ability.target()) {
            case NEAREST -> candidates.sort(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(center)));
            case FARTHEST -> candidates.sort(Comparator.comparingDouble((Player player) -> player.getLocation().distanceSquared(center)).reversed());
            case RANDOM -> Collections.shuffle(candidates);
            case TOP_DAMAGE -> candidates.sort(Comparator.comparingDouble((Player player) -> boss.damage().damageOf(player.getUniqueId())).reversed());
            case TARGET -> {
                if (boss.entity().getTarget() instanceof Player target && candidates.contains(target)) {
                    return new ArrayList<>(List.of(target));
                }
                candidates.sort(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(center)));
                return new ArrayList<>(candidates.subList(0, 1));
            }
            case ALL -> {
            }
        }
        return new ArrayList<>(candidates.subList(0, Math.min(ability.maxTargets(), candidates.size())));
    }

    // ----------------------------------------------------------------- casting

    public void cast(ActiveBoss boss, AbilitySpec ability, List<Player> fighters) {
        Mob mob = boss.entity();
        List<Player> targets = targets(boss, ability, fighters);
        Map<String, String> vars = manager.placeholders(boss);
        vars.put("ability", ability.id());
        if (!ability.message().isEmpty() || !ability.title().isEmpty() || !ability.subtitle().isEmpty()) {
            for (Player player : fighters) {
                if (!ability.message().isEmpty()) {
                    player.sendMessage(MessageService.format(ability.message(), vars));
                }
                if (!ability.title().isEmpty() || !ability.subtitle().isEmpty()) {
                    player.showTitle(MessageService.title(ability.title(), ability.subtitle(), vars, 3, 30, 8));
                }
            }
        }
        ability.sound().play(mob.getLocation());
        switch (ability.type()) {
            case LIGHTNING -> lightning(boss, ability, targets);
            case PROJECTILE -> projectiles(boss, ability, targets);
            case SHOCKWAVE -> shockwave(boss, ability);
            case METEOR -> meteors(boss, ability, targets);
            case LASER -> laser(boss, ability, targets);
            case PULL -> pull(boss, ability, inRange(boss, fighters, ability.range()));
            case THROW -> throwUp(boss, ability, targets);
            case LEAP -> leap(boss, ability, targets);
            case TELEPORT -> teleport(boss, ability, targets);
            case SUMMON -> {
                summon(boss, ability.minion(), ability.count(), ability.radius(), ability.maxMinions());
                ability.particle().spawn(mob.getLocation().add(0, 1, 0), 30, 1.2);
            }
            case POTION -> forEach(targets, player -> {
                for (EffectSpec effect : ability.effects()) {
                    player.addPotionEffect(effect.create());
                }
                ability.particle().spawn(player.getLocation().add(0, 1, 0));
            });
            case BUFF -> {
                for (EffectSpec effect : ability.effects()) {
                    mob.addPotionEffect(new PotionEffect(effect.type(), effect.durationTicks() == PotionEffect.INFINITE_DURATION
                            ? ability.durationTicks() : effect.durationTicks(), effect.amplifier(), false, true, true));
                }
                ability.particle().spawn(mob.getLocation().add(0, 1.2, 0), 25, 0.8);
            }
            case HEAL -> {
                manager.heal(boss, HealthMath.amount(ability.heal(), boss.maxHealth()));
                ability.particle().spawn(mob.getLocation().add(0, mob.getHeight() + 0.3, 0), 12, 0.6);
            }
            case SHIELD -> boss.shield(ability.durationTicks());
            case FREEZE -> forEach(targets, player -> {
                player.setFreezeTicks(Math.max(player.getFreezeTicks(), ability.durationTicks() + 140));
                var slowness = Registries.effect("slowness");
                if (slowness != null) {
                    player.addPotionEffect(new PotionEffect(slowness, ability.durationTicks(), 3, false, true, true));
                }
                ability.particle().spawn(player.getLocation().add(0, 1, 0), 30, 0.5);
                hurt(boss, player, ability.damage());
            });
            case FIRE -> forEach(targets, player -> {
                player.setFireTicks(Math.max(player.getFireTicks(), ability.fireTicks() > 0 ? ability.fireTicks() : ability.durationTicks()));
                ability.particle().spawn(player.getLocation().add(0, 1, 0), 20, 0.4);
                hurt(boss, player, ability.damage());
            });
            case EXPLOSION -> explode(boss, ability, mob.getLocation());
            case COMMAND -> {
                for (Player player : targets) {
                    Map<String, String> playerVars = new java.util.HashMap<>(vars);
                    playerVars.put("player", player.getName());
                    playerVars.put("uuid", player.getUniqueId().toString());
                    manager.runCommands(ability.commands(), playerVars, player);
                }
            }
        }
    }

    // ----------------------------------------------------------------- helpers

    /**
     * Runs on the target's thread; right away if that's the current one.
     */
    private void onEntity(Entity entity, Runnable task) {
        if (Bukkit.isOwnedByCurrentRegion(entity)) {
            task.run();
        } else {
            SchedulerUtils.runForEntity(plugin, entity, task);
        }
    }

    private void forEach(List<Player> players, Consumer<Player> action) {
        for (Player player : players) {
            onEntity(player, () -> action.accept(player));
        }
    }

    private void hurt(ActiveBoss boss, Player player, double amount) {
        if (amount <= 0D || !BossManager.targetable(player)) {
            return;
        }
        double scaled = amount * boss.phaseDamageMultiplier();
        CASTING.set(Boolean.TRUE);
        try {
            player.damage(scaled, boss.entity());
        } finally {
            CASTING.set(Boolean.FALSE);
        }
    }

    private void later(ActiveBoss boss, long delay, Runnable task) {
        if (delay <= 0) {
            task.run();
            return;
        }
        SchedulerUtils.runForEntityLater(plugin, boss.entity(), () -> {
            if (!boss.ended()) {
                task.run();
            }
        }, delay);
    }

    /**
     * Shows a warning circle every few ticks until the attack lands.
     */
    private void warn(ActiveBoss boss, AbilitySpec ability, Location center, double radius) {
        if (!ability.warningParticle().present() || ability.warningTicks() <= 0) {
            return;
        }
        for (long t = 0; t < ability.warningTicks(); t += 5) {
            later(boss, t, () -> ability.warningParticle().ring(center, radius));
        }
    }

    private List<Player> playersNear(Location center, double radius) {
        List<Player> result = new ArrayList<>();
        if (center.getWorld() == null) {
            return result;
        }
        for (Player player : center.getWorld().getNearbyPlayers(center, radius)) {
            if (BossManager.targetable(player)) {
                result.add(player);
            }
        }
        return result;
    }

    private static Location ground(Location location) {
        Location copy = location.clone();
        World world = copy.getWorld();
        if (world == null) {
            return copy;
        }
        int minY = world.getMinHeight();
        for (int i = 0; i < 6 && copy.getBlockY() > minY && copy.clone().subtract(0, 1, 0).getBlock().isPassable(); i++) {
            copy.subtract(0, 1, 0);
        }
        return copy;
    }

    // ----------------------------------------------------------------- abilities

    private void lightning(ActiveBoss boss, AbilitySpec ability, List<Player> targets) {
        for (Player target : targets) {
            Location spot = ground(target.getLocation());
            warn(boss, ability, spot, ability.radius());
            later(boss, ability.warningTicks(), () -> {
                spot.getWorld().strikeLightningEffect(spot);
                ability.particle().spawn(spot.clone().add(0, 0.5, 0), 25, ability.radius() / 2);
                for (Player player : playersNear(spot, ability.radius())) {
                    onEntity(player, () -> {
                        hurt(boss, player, ability.damage());
                        if (ability.fireTicks() > 0) {
                            player.setFireTicks(Math.max(player.getFireTicks(), ability.fireTicks()));
                        }
                    });
                }
            });
        }
    }

    private Class<? extends Projectile> projectileClass(String name) {
        return switch (name == null ? "FIREBALL" : name.trim().toUpperCase(Locale.ROOT)) {
            case "SMALL_FIREBALL", "BLAZE" -> SmallFireball.class;
            case "WITHER_SKULL", "SKULL" -> WitherSkull.class;
            case "ARROW", "ARROWS" -> Arrow.class;
            case "SNOWBALL" -> Snowball.class;
            case "DRAGON_FIREBALL" -> DragonFireball.class;
            case "TRIDENT" -> Trident.class;
            case "SHULKER_BULLET" -> ShulkerBullet.class;
            case "LLAMA_SPIT", "SPIT" -> LlamaSpit.class;
            case "WIND_CHARGE" -> WindCharge.class;
            default -> Fireball.class;
        };
    }

    private void projectiles(ActiveBoss boss, AbilitySpec ability, List<Player> targets) {
        Class<? extends Projectile> type = projectileClass(ability.projectile());
        Mob mob = boss.entity();
        for (int shot = 0; shot < ability.count(); shot++) {
            long delay = shot * 4L;
            for (Player target : targets) {
                later(boss, delay, () -> {
                    if (!target.isValid() || target.getWorld() != mob.getWorld()) {
                        return;
                    }
                    Location eye = mob.getEyeLocation();
                    Vector direction = target.getEyeLocation().toVector().subtract(eye.toVector());
                    if (direction.lengthSquared() < 0.01) {
                        return;
                    }
                    direction.normalize();
                    if (ability.spread() > 0) {
                        ThreadLocalRandom random = ThreadLocalRandom.current();
                        direction.add(new Vector(random.nextGaussian(), random.nextGaussian(), random.nextGaussian())
                                .multiply(ability.spread() * 0.1)).normalize();
                    }
                    Projectile projectile;
                    try {
                        projectile = mob.launchProjectile(type, direction.clone().multiply(ability.speed()));
                    } catch (RuntimeException failure) {
                        return;
                    }
                    tagProjectile(boss, projectile, ability.damage());
                    if (projectile instanceof Fireball fireball) {
                        fireball.setYield(ability.power());
                        fireball.setIsIncendiary(false);
                        fireball.setDirection(direction);
                    }
                    if (projectile instanceof AbstractArrow arrow) {
                        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                    }
                    if (projectile instanceof ShulkerBullet bullet) {
                        bullet.setTarget(target);
                    }
                    SchedulerUtils.runForEntityLater(plugin, projectile, projectile::remove, 200L);
                });
            }
        }
    }

    public void tagProjectile(ActiveBoss boss, Projectile projectile, double damage) {
        projectile.getPersistentDataContainer().set(manager.projectileKey(), PersistentDataType.STRING, boss.runId().toString());
        projectile.getPersistentDataContainer().set(damageKey, PersistentDataType.DOUBLE, damage);
    }

    private void shockwave(ActiveBoss boss, AbilitySpec ability) {
        Mob mob = boss.entity();
        warn(boss, ability, ground(mob.getLocation()), ability.radius());
        later(boss, ability.warningTicks(), () -> {
            Location center = mob.getLocation();
            for (int ring = 1; ring <= 3; ring++) {
                double radius = ability.radius() * ring / 3D;
                later(boss, (ring - 1) * 2L, () -> ability.particle().ring(mob.getLocation(), radius));
            }
            for (Player player : playersNear(center, ability.radius())) {
                onEntity(player, () -> {
                    hurt(boss, player, ability.damage());
                    knock(player, center, ability.knockback(), ability.vertical());
                });
            }
        });
    }

    private static void knock(Player player, Location from, double strength, double vertical) {
        Vector push = player.getLocation().toVector().subtract(from.toVector()).setY(0);
        if (push.lengthSquared() < 0.0001) {
            push = new Vector(ThreadLocalRandom.current().nextDouble(-1, 1), 0, ThreadLocalRandom.current().nextDouble(-1, 1));
        }
        push.normalize().multiply(strength).setY(vertical);
        player.setVelocity(push);
    }

    private void meteors(ActiveBoss boss, AbilitySpec ability, List<Player> targets) {
        if (targets.isEmpty()) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < ability.count(); i++) {
            Player target = targets.get(i % targets.size());
            Location spot = target.getLocation();
            if (i >= targets.size()) {
                spot.add(random.nextDouble(-ability.radius() * 2, ability.radius() * 2), 0,
                        random.nextDouble(-ability.radius() * 2, ability.radius() * 2));
            }
            Location impact = ground(spot);
            long stagger = i * 3L;
            later(boss, stagger, () -> warn(boss, ability, impact, ability.radius()));
            later(boss, stagger + ability.warningTicks(), () -> {
                Location sky = impact.clone().add(0, 12, 0);
                ability.particle().line(sky, impact, 0.6);
                Effects.ParticleSpec.parse("EXPLOSION", null, 1F, 2, 0.2, 0).spawn(impact.clone().add(0, 0.5, 0));
                ability.sound().play(impact);
                for (Player player : playersNear(impact, ability.radius())) {
                    onEntity(player, () -> {
                        hurt(boss, player, ability.damage());
                        knock(player, impact, 0.6, 0.4);
                        if (ability.fireTicks() > 0) {
                            player.setFireTicks(Math.max(player.getFireTicks(), ability.fireTicks()));
                        }
                    });
                }
            });
        }
    }

    private void laser(ActiveBoss boss, AbilitySpec ability, List<Player> targets) {
        Mob mob = boss.entity();
        for (Player target : targets) {
            Location locked = target.getEyeLocation().subtract(0, 0.3, 0);
            if (ability.warningParticle().present()) {
                for (long t = 0; t < ability.warningTicks(); t += 4) {
                    later(boss, t, () -> ability.warningParticle().line(mob.getEyeLocation(), locked, 0.5));
                }
            }
            later(boss, ability.warningTicks(), () -> {
                Location start = mob.getEyeLocation();
                if (start.getWorld() != locked.getWorld()) {
                    return;
                }
                Vector direction = locked.toVector().subtract(start.toVector());
                if (direction.lengthSquared() < 0.01) {
                    return;
                }
                Location end = start.clone().add(direction.clone().normalize().multiply(ability.range()));
                ability.particle().line(start, end, 0.3);
                for (Player player : playersNear(start, ability.range())) {
                    double distance = distanceToSegment(player.getLocation().add(0, 1, 0).toVector(), start.toVector(), end.toVector());
                    if (distance <= ability.radius()) {
                        onEntity(player, () -> {
                            hurt(boss, player, ability.damage());
                            if (ability.fireTicks() > 0) {
                                player.setFireTicks(Math.max(player.getFireTicks(), ability.fireTicks()));
                            }
                        });
                    }
                }
            });
        }
    }

    static double distanceToSegment(Vector point, Vector a, Vector b) {
        Vector ab = b.clone().subtract(a);
        double lengthSquared = ab.lengthSquared();
        if (lengthSquared == 0) {
            return point.distance(a);
        }
        double t = Math.max(0, Math.min(1, point.clone().subtract(a).dot(ab) / lengthSquared));
        return point.distance(a.clone().add(ab.multiply(t)));
    }

    private void pull(ActiveBoss boss, AbilitySpec ability, List<Player> players) {
        Location center = boss.entity().getLocation();
        for (Player player : players) {
            onEntity(player, () -> {
                Vector pull = center.toVector().subtract(player.getLocation().toVector());
                double distance = pull.length();
                if (distance > 0.5) {
                    pull.normalize().multiply(Math.min(3D, ability.knockback() * Math.max(1D, distance / 6D))).setY(0.35);
                    player.setVelocity(pull);
                }
                ability.particle().line(player.getLocation().add(0, 1, 0), center.clone().add(0, 1, 0), 0.6);
                hurt(boss, player, ability.damage());
            });
        }
    }

    public void pullToBoss(ActiveBoss boss, Player player) {
        Location center = boss.entity().getLocation();
        onEntity(player, () -> {
            Vector pull = center.toVector().subtract(player.getLocation().toVector());
            if (pull.lengthSquared() > 0.25) {
                player.setVelocity(pull.normalize().multiply(1.8).setY(0.4));
            }
            teleportParticle.spawn(player.getLocation().add(0, 1, 0));
        });
    }

    private void throwUp(ActiveBoss boss, AbilitySpec ability, List<Player> targets) {
        forEach(targets, player -> {
            Vector velocity = player.getVelocity();
            velocity.setY(ability.vertical());
            player.setVelocity(velocity);
            ability.particle().spawn(player.getLocation(), 20, 0.5);
            hurt(boss, player, ability.damage());
        });
    }

    private void leap(ActiveBoss boss, AbilitySpec ability, List<Player> targets) {
        if (targets.isEmpty()) {
            return;
        }
        Mob mob = boss.entity();
        Player target = targets.get(0);
        Vector direction = target.getLocation().toVector().subtract(mob.getLocation().toVector());
        double distance = Math.sqrt(direction.getX() * direction.getX() + direction.getZ() * direction.getZ());
        direction.setY(0);
        if (direction.lengthSquared() > 0.01) {
            direction.normalize().multiply(Math.min(2.6D, distance * 0.17D));
        }
        direction.setY(Math.max(0.6D, Math.min(1.3D, 0.6D + distance * 0.03D)));
        mob.setVelocity(direction);
        ability.particle().spawn(mob.getLocation(), 20, 0.6);
        landing(boss, ability, 1);
    }

    private void landing(ActiveBoss boss, AbilitySpec ability, int attempt) {
        later(boss, 2L, () -> {
            Mob mob = boss.entity();
            if (attempt < 4 || (!mob.isOnGround() && attempt < 30)) {
                landing(boss, ability, attempt + 1);
                return;
            }
            Location center = mob.getLocation();
            ability.particle().ring(center, ability.radius());
            Effects.ParticleSpec.parse("EXPLOSION", null, 1F, 1, 0, 0).spawn(center);
            ability.sound().play(center);
            for (Player player : playersNear(center, ability.radius())) {
                onEntity(player, () -> {
                    hurt(boss, player, ability.damage());
                    knock(player, center, Math.max(0.6D, ability.knockback()), 0.5D);
                });
            }
        });
    }

    private void teleport(ActiveBoss boss, AbilitySpec ability, List<Player> targets) {
        if (targets.isEmpty()) {
            return;
        }
        Player target = targets.get(0);
        Location destination;
        String mode = ability.teleportMode().toUpperCase(Locale.ROOT);
        Location targetLocation = target.getLocation();
        if (mode.startsWith("BEHIND")) {
            Vector back = targetLocation.getDirection().setY(0);
            if (back.lengthSquared() < 0.01) {
                back = new Vector(1, 0, 0);
            }
            destination = targetLocation.clone().subtract(back.normalize().multiply(2));
            destination.setDirection(targetLocation.toVector().subtract(destination.toVector()));
        } else if (mode.startsWith("RANDOM")) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            destination = boss.entity().getLocation().add(random.nextDouble(-ability.radius() * 3, ability.radius() * 3), 0,
                    random.nextDouble(-ability.radius() * 3, ability.radius() * 3));
        } else {
            destination = targetLocation.clone().add(ThreadLocalRandom.current().nextDouble(-1.5, 1.5), 0,
                    ThreadLocalRandom.current().nextDouble(-1.5, 1.5));
        }
        teleportNear(boss, safe(destination, targetLocation));
    }

    public void teleportNear(ActiveBoss boss, Location destination) {
        Mob mob = boss.entity();
        Location safe = safe(destination, destination);
        teleportParticle.spawn(mob.getLocation().add(0, 1, 0));
        mob.teleportAsync(safe).thenAccept(done -> {
            if (Boolean.TRUE.equals(done)) {
                SchedulerUtils.runForEntity(plugin, mob, () -> teleportParticle.spawn(mob.getLocation().add(0, 1, 0)));
            }
        });
    }

    private static Location safe(Location wanted, Location fallback) {
        World world = wanted.getWorld();
        if (world == null) {
            return fallback;
        }
        for (int dy = 0; dy <= 3; dy++) {
            for (int sign : new int[]{1, -1}) {
                Location check = wanted.clone().add(0, dy * sign, 0);
                Block feet = check.getBlock();
                if (feet.isPassable() && feet.getRelative(0, 1, 0).isPassable() && !feet.getRelative(0, -1, 0).isPassable()) {
                    Location result = feet.getLocation().add(0.5, 0, 0.5);
                    result.setYaw(wanted.getYaw());
                    result.setPitch(wanted.getPitch());
                    return result;
                }
            }
        }
        return fallback;
    }

    private void explode(ActiveBoss boss, AbilitySpec ability, Location center) {
        ability.particle().spawn(center.clone().add(0, 1, 0), 1, 0);
        CASTING.set(Boolean.TRUE);
        try {
            center.getWorld().createExplosion(center, ability.power(), false, false, boss.entity());
        } finally {
            CASTING.set(Boolean.FALSE);
        }
    }

    public void shieldParticles(ActiveBoss boss) {
        Mob mob = boss.entity();
        Location base = mob.getLocation();
        double radius = Math.max(0.8D, mob.getWidth());
        shieldParticle.ring(base.clone().add(0, 0.2, 0), radius);
        shieldParticle.ring(base.clone().add(0, mob.getHeight() * 0.6, 0), radius);
    }

    // ----------------------------------------------------------------- minions

    public void summon(ActiveBoss boss, MinionSpec spec, int count, double radius, int maxAlive) {
        if (spec == null) {
            return;
        }
        Mob mob = boss.entity();
        int room = Math.max(0, maxAlive - boss.minions().size());
        int amount = Math.min(count, room);
        Class<? extends Entity> type = spec.type().getEntityClass();
        if (type == null) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < amount; i++) {
            Location wanted = mob.getLocation().add(random.nextDouble(-radius, radius), 0, random.nextDouble(-radius, radius));
            Location spot = safe(wanted, mob.getLocation());
            Consumer<Entity> prepare = entity -> prepareMinion(boss, spec, entity);
            Entity spawned;
            try {
                spawned = spot.getWorld().spawn(spot, type, prepare);
            } catch (RuntimeException failure) {
                continue;
            }
            if (!(spawned instanceof LivingEntity living) || !spawned.isValid()) {
                continue;
            }
            manager.registerMinion(boss, living);
            if (living instanceof Mob minionMob && mob.getTarget() != null) {
                minionMob.setTarget(mob.getTarget());
            }
            if (spec.lifetimeTicks() > 0) {
                SchedulerUtils.runForEntityLater(plugin, living, () -> {
                    manager.minionGone(living);
                    living.remove();
                }, spec.lifetimeTicks());
            }
        }
    }

    private void prepareMinion(ActiveBoss boss, MinionSpec spec, Entity raw) {
        if (!(raw instanceof LivingEntity living)) {
            return;
        }
        if (spec.name() != null && !spec.name().isEmpty()) {
            living.customName(TextParser.parse(spec.name()));
            living.setCustomNameVisible(true);
        }
        living.setRemoveWhenFarAway(false);
        living.setPersistent(false);
        living.setCanPickupItems(false);
        living.getPersistentDataContainer().set(new NamespacedKey(plugin, "minion"), PersistentDataType.STRING, boss.runId().toString());
        var maxHealth = Registries.maxHealth();
        if (maxHealth != null && living.getAttribute(maxHealth) != null) {
            living.getAttribute(maxHealth).setBaseValue(Math.min(1024D, spec.health()));
            living.setHealth(Math.min(1024D, spec.health()));
        }
        var attack = Registries.attackDamage();
        if (spec.damage() != null && attack != null && living.getAttribute(attack) != null) {
            living.getAttribute(attack).setBaseValue(spec.damage());
        }
        var speed = Registries.movementSpeed();
        if (spec.speed() != null && speed != null && living.getAttribute(speed) != null) {
            living.getAttribute(speed).setBaseValue(spec.speed());
        }
        if (living instanceof Ageable ageable) {
            if (spec.baby()) {
                ageable.setBaby();
            } else {
                ageable.setAdult();
            }
        }
        if (!spec.equipment().isEmpty() && living.getEquipment() != null) {
            living.getEquipment().clear();
        }
        me.rexsystems.rexBosses.boss.EquipmentSet.clearDropChances(living);
        spec.equipment().apply(living);
        for (EffectSpec effect : spec.effects()) {
            living.addPotionEffect(new PotionEffect(effect.type(), PotionEffect.INFINITE_DURATION, effect.amplifier(), false, false, true));
        }
    }
}
