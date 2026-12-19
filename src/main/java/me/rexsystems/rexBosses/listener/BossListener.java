package me.rexsystems.rexBosses.listener;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.ability.AbilityRunner;
import me.rexsystems.rexBosses.api.BossDeathEvent;
import me.rexsystems.rexBosses.boss.ActiveBoss;
import me.rexsystems.rexBosses.boss.BossManager;
import me.rexsystems.rexBosses.config.Settings;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.SlimeSplitEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.projectiles.ProjectileSource;

import java.util.List;

/**
 * Damage in and out of bosses, deaths, and the protections that keep bosses from being cheesed or broken by
 * vanilla behaviour (sunlight, portals, name tags, slimes splitting, creepers exploding, and so on).
 */
public final class BossListener implements Listener {

    private final RexBosses plugin;

    public BossListener(RexBosses plugin) {
        this.plugin = plugin;
    }

    private BossManager bosses() {
        return plugin.bosses();
    }

    private Settings settings() {
        return plugin.getConfigManager().settings();
    }

    /**
     * Player behind a hit: the attacker, the shooter of a projectile, the owner of a pet, or whoever lit the TNT.
     */
    private Player responsible(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            return shooter instanceof Player player ? player : null;
        }
        if (damager instanceof Tameable tameable && settings().countPets()) {
            return tameable.getOwner() instanceof Player player ? player : null;
        }
        if (damager instanceof TNTPrimed tnt) {
            return tnt.getSource() instanceof Player player ? player : null;
        }
        if (damager instanceof AreaEffectCloud cloud) {
            return cloud.getSource() instanceof Player player ? player : null;
        }
        return null;
    }

    /**
     * The entity that really caused a hit: the shooter of a projectile, or the damager itself.
     */
    private static Entity source(Entity damager) {
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            return shooter;
        }
        return damager;
    }

    // ----------------------------------------------------------------- damage to bosses

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBossDamaged(EntityDamageEvent event) {
        ActiveBoss boss = bosses().byEntity(event.getEntity());
        if (boss == null) {
            return;
        }
        if (boss.ended()) {
            event.setCancelled(true);
            return;
        }
        String cause = event.getCause().name();
        if (boss.definition().immunities().contains(cause)) {
            event.setCancelled(true);
            return;
        }
        Player attacker = null;
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            Entity source = source(damager);
            if (source == boss.entity() || bosses().projectileOwner(damager) != null || bosses().byEntity(source) != null
                    || bosses().isMinion(source)) {
                event.setCancelled(true);
                return;
            }
            attacker = responsible(damager);
            if (attacker != null && boss.arena() != null && settings().arenaOnlyDamage()
                    && !boss.arena().contains(attacker.getLocation()) && attacker.getGameMode() != GameMode.CREATIVE) {
                event.setCancelled(true);
                plugin.getConfigManager().messages().send(attacker, "outside-arena");
                return;
            }
        }
        if (boss.shielded()) {
            event.setCancelled(true);
            if (attacker != null) {
                plugin.getConfigManager().messages().send(attacker, "boss-shielded");
            }
            return;
        }
        bosses().applyDamage(boss, event, attacker);
    }

    // ----------------------------------------------------------------- damage from bosses

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBossAttack(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        Entity source = source(damager);
        ActiveBoss boss = bosses().byEntity(damager);
        boolean projectile = false;
        if (boss == null) {
            boss = bosses().projectileOwner(damager);
            if (boss == null && source != damager) {
                boss = bosses().byEntity(source);
            }
            projectile = boss != null;
        }
        if (boss == null) {
            ActiveBoss owner = bosses().minionOwner(source);
            if (owner != null && settings().preventMinionTeamDamage()
                    && (bosses().byEntity(event.getEntity()) == owner || bosses().minionOwner(event.getEntity()) == owner)) {
                event.setCancelled(true);
            }
            return;
        }
        Entity victim = event.getEntity();
        if (bosses().byEntity(victim) == boss || bosses().minionOwner(victim) == boss) {
            event.setCancelled(true);
            return;
        }
        if (victim instanceof Player) {
            boss.lastHitOnPlayer(boss.ticks());
        }
        if (AbilityRunner.casting()) {
            return;
        }
        if (projectile) {
            Double custom = damager.getPersistentDataContainer().get(plugin.bosses().abilities().damageKey(), PersistentDataType.DOUBLE);
            if (custom != null && custom > 0) {
                event.setDamage(custom * boss.phaseDamageMultiplier());
            } else {
                event.setDamage(event.getDamage() * boss.definition().stats().damageMultiplier() * boss.phaseDamageMultiplier());
            }
        } else {
            event.setDamage(event.getDamage() * boss.definition().stats().damageMultiplier() * boss.phaseDamageMultiplier());
        }
    }

    // ----------------------------------------------------------------- deaths

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        ActiveBoss boss = bosses().byEntity(entity);
        if (boss != null) {
            handleBossDeath(boss, event);
            return;
        }
        ActiveBoss owner = bosses().minionOwner(entity);
        if (owner != null) {
            bosses().minionGone(entity);
            if (!owner.definition().drops().minionDrops()) {
                event.getDrops().clear();
                event.setDroppedExp(0);
            }
        } else if (bosses().isBossEntity(entity)) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    private void handleBossDeath(ActiveBoss boss, EntityDeathEvent event) {
        if (boss.ended()) {
            return;
        }
        if (!boss.definition().drops().vanilla()) {
            event.getDrops().clear();
        }
        event.setDroppedExp(boss.definition().drops().xp());
        if (boss.damage().isEmpty()) {
            bosses().end(boss, BossManager.EndReason.KILLED);
            return;
        }
        List<BossDeathEvent.Damager> ranking = plugin.rewards().payOut(boss);
        bosses().end(boss, BossManager.EndReason.KILLED);
        Bukkit.getPluginManager().callEvent(new BossDeathEvent(boss.id(), entityLocation(event), ranking,
                boss.damage().lastHitter(), System.currentTimeMillis() - boss.spawnedAt()));
    }

    private static org.bukkit.Location entityLocation(EntityDeathEvent event) {
        return event.getEntity().getLocation();
    }

    // ----------------------------------------------------------------- protections

    @EventHandler(ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent event) {
        if (bosses().byEntity(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (event instanceof EntityCombustByEntityEvent || event instanceof EntityCombustByBlockEvent) {
            return;
        }
        if (bosses().byEntity(event.getEntity()) != null || bosses().isMinion(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(EntityPortalEvent event) {
        if (bosses().byEntity(event.getEntity()) != null || bosses().isMinion(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (bosses().byEntity(event.getEntity()) != null || bosses().isMinion(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSplit(SlimeSplitEvent event) {
        if (bosses().byEntity(event.getEntity()) != null || bosses().isMinion(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPrime(ExplosionPrimeEvent event) {
        if (bosses().byEntity(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        if (settings().blockDamage()) {
            return;
        }
        Entity entity = event.getEntity();
        if (bosses().byEntity(entity) != null || bosses().projectileOwner(entity) != null || bosses().isMinion(entity)) {
            event.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onChangeBlock(EntityChangeBlockEvent event) {
        if (settings().blockDamage()) {
            return;
        }
        if (bosses().byEntity(event.getEntity()) != null || bosses().isMinion(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTame(EntityTameEvent event) {
        if (bosses().byEntity(event.getEntity()) != null || bosses().isMinion(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (bosses().byEntity(event.getRightClicked()) != null || bosses().isMinion(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        LivingEntity target = event.getTarget();
        if (target == null) {
            return;
        }
        ActiveBoss boss = bosses().byEntity(event.getEntity());
        ActiveBoss owner = boss != null ? boss : bosses().minionOwner(event.getEntity());
        if (owner == null) {
            return;
        }
        // Bosses and their minions only fight players; they never turn on each other or wander off after mobs.
        if (!(target instanceof Player player) || !BossManager.targetable(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        bosses().sweep(event.getEntities());
    }
}
