package me.rexsystems.rexBosses.menu;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.config.MenuSettings;
import me.rexsystems.rexBosses.storage.SqlStorage;
import me.rexsystems.rexBosses.util.SchedulerUtils;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Boss loot that didn't fit, or that was won while offline. Items are removed from the database before they are
 * given, so nothing can be claimed twice; anything that still doesn't fit goes straight back.
 */
public final class ClaimMenu extends Menu {

    private ClaimMenu(RexBosses plugin, Player viewer, List<SqlStorage.PendingItem> items) {
        super(plugin, viewer);
        build(items);
    }

    public static void open(RexBosses plugin, Player player) {
        plugin.storage().pending(player.getUniqueId()).thenAccept(items ->
                SchedulerUtils.runForPlayer(plugin, player, () -> new ClaimMenu(plugin, player, items).open()));
    }

    private void build(List<SqlStorage.PendingItem> items) {
        MenuSettings menus = plugin.getConfigManager().menus();
        create(6, menus.claimTitle(), Map.of());
        int slot = 0;
        for (SqlStorage.PendingItem pending : items) {
            if (slot >= 45) {
                break;
            }
            ItemStack item;
            try {
                item = ItemStack.deserializeBytes(pending.item());
            } catch (RuntimeException failure) {
                continue;
            }
            set(slot++, item, event -> claim(List.of(pending)));
        }
        set(45, menus.previous().build(), event -> BossesMenu.open(plugin, viewer, 0));
        if (!items.isEmpty()) {
            set(49, menus.claimAll().build(), event -> claim(items.subList(0, Math.min(45, items.size()))));
        }
        set(53, menus.close().build(), event -> close());
        fill(menus.filler());
    }

    private void claim(List<SqlStorage.PendingItem> items) {
        CompletableFuture<?>[] futures = new CompletableFuture<?>[items.size()];
        for (int i = 0; i < items.size(); i++) {
            SqlStorage.PendingItem pending = items.get(i);
            futures[i] = plugin.storage().takePending(viewer.getUniqueId(), pending.id()).thenAccept(taken -> {
                if (taken) {
                    SchedulerUtils.runForPlayer(plugin, viewer, () -> give(pending));
                }
            });
        }
        CompletableFuture.allOf(futures).thenRun(() -> ClaimMenu.open(plugin, viewer));
    }

    private void give(SqlStorage.PendingItem pending) {
        ItemStack item;
        try {
            item = ItemStack.deserializeBytes(pending.item());
        } catch (RuntimeException failure) {
            plugin.getLogger().warning("Dropped an unreadable unclaimed item for " + viewer.getName());
            return;
        }
        Map<Integer, ItemStack> leftovers = viewer.getInventory().addItem(item);
        if (!leftovers.isEmpty()) {
            for (ItemStack leftover : leftovers.values()) {
                plugin.storage().addPending(viewer.getUniqueId(), pending.boss(), leftover.serializeAsBytes());
            }
            plugin.getConfigManager().messages().send(viewer, "claim-full");
        }
    }
}
