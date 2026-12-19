package me.rexsystems.rexBosses.listener;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.api.BossSpawnEvent;
import me.rexsystems.rexBosses.arena.Arena;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.ItemSpec;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.SchedulerUtils;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads stats on join, reminds players of unclaimed loot, and handles boss spawn eggs.
 */
public final class PlayerListener implements Listener {

    private final RexBosses plugin;
    private final NamespacedKey eggKey;
    private final Map<String, Long> eggCooldowns = new ConcurrentHashMap<>();

    public PlayerListener(RexBosses plugin) {
        this.plugin = plugin;
        this.eggKey = new NamespacedKey(plugin, "egg");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.storage().loadPlayer(player.getUniqueId());
        SchedulerUtils.runForEntityLater(plugin, player, () -> {
            int pending = plugin.storage().cachedPendingCount(player.getUniqueId());
            if (pending > 0 && player.isOnline()) {
                plugin.getConfigManager().messages().send(player, "claim-reminder", "count", String.valueOf(pending));
            }
        }, 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        plugin.storage().unloadPlayer(id);
        eggCooldowns.keySet().removeIf(key -> key.startsWith(id.toString()));
    }

    // ----------------------------------------------------------------- eggs

    public ItemStack createEgg(BossDefinition definition, int amount) {
        ItemSpec spec = definition.egg().item();
        ItemStack item = spec.build(MessageService.vars("name", definition.displayName(), "id", definition.id(),
                "health", me.rexsystems.rexBosses.util.Numbers.whole(definition.health())));
        item.setAmount(Math.max(1, Math.min(item.getMaxStackSize(), amount)));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(eggKey, PersistentDataType.STRING, definition.id());
            item.setItemMeta(meta);
        }
        return item;
    }

    private String eggBoss(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(eggKey, PersistentDataType.STRING);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUseEgg(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        String bossId = eggBoss(item);
        if (bossId == null) {
            return;
        }
        // Never let the vanilla spawn egg behaviour run.
        event.setCancelled(true);
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Player player = event.getPlayer();
        MessageService messages = plugin.getConfigManager().messages();
        BossDefinition definition = plugin.getConfigManager().boss(bossId);
        if (definition == null || !definition.egg().enabled()) {
            messages.send(player, "egg-disabled");
            return;
        }
        if (!player.hasPermission("rexbosses.egg.use") && !player.hasPermission("rexbosses.egg.use." + definition.id())) {
            messages.send(player, "no-permission");
            return;
        }
        Block block = event.getClickedBlock();
        Location location = block.getRelative(event.getBlockFace()).getLocation().add(0.5, 0, 0.5);
        location.setYaw(player.getLocation().getYaw() + 180F);
        if (!definition.egg().worlds().isEmpty()
                && definition.egg().worlds().stream().noneMatch(world -> world.equalsIgnoreCase(location.getWorld().getName()))) {
            messages.send(player, "egg-wrong-world");
            return;
        }
        Arena arena = null;
        if (definition.egg().arenaOnly()) {
            for (Arena candidate : plugin.arenas().all()) {
                if (candidate.contains(location)) {
                    arena = candidate;
                    break;
                }
            }
            if (arena == null) {
                messages.send(player, "egg-arena-only");
                return;
            }
        }
        String cooldownKey = player.getUniqueId() + ":" + definition.id();
        long now = System.currentTimeMillis();
        Long until = eggCooldowns.get(cooldownKey);
        if (until != null && until > now && !player.hasPermission("rexbosses.bypass.cooldown")) {
            messages.send(player, "egg-cooldown", "time", Durations.format(Duration.ofMillis(until - now)));
            return;
        }
        EquipmentSlot hand = event.getHand();
        Arena finalArena = arena;
        plugin.bosses().spawn(definition, location, finalArena, BossSpawnEvent.Cause.EGG, result -> SchedulerUtils.runForPlayer(plugin, player, () -> {
            if (!result.ok()) {
                messages.send(player, result.error(), "name", definition.displayName(),
                        "max", String.valueOf(definition.spawn().maxAlive()));
                return;
            }
            if (definition.egg().cooldownTicks() > 0) {
                eggCooldowns.put(cooldownKey, System.currentTimeMillis() + definition.egg().cooldownTicks() * 50L);
            }
            if (player.getGameMode() != GameMode.CREATIVE) {
                ItemStack held = hand == EquipmentSlot.OFF_HAND ? player.getInventory().getItemInOffHand()
                        : player.getInventory().getItemInMainHand();
                if (definition.id().equals(eggBoss(held))) {
                    held.setAmount(held.getAmount() - 1);
                }
            }
            messages.send(player, "egg-used", "name", definition.displayName());
        }));
    }

    @EventHandler(ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent event) {
        if (eggBoss(event.getItem()) != null) {
            event.setCancelled(true);
        }
    }

    public static String normalize(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }
}
