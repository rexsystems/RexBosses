package me.rexsystems.rexBosses.menu;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.util.ItemSpec;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Base for the plugin's chest menus. Every click inside one is cancelled; buttons run their own action.
 */
public abstract class Menu implements InventoryHolder {

    protected final RexBosses plugin;
    protected final Player viewer;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();
    private Inventory inventory;

    protected Menu(RexBosses plugin, Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    protected void create(int rows, String title, Map<String, String> vars) {
        inventory = Bukkit.createInventory(this, Math.max(1, Math.min(6, rows)) * 9, MessageService.format(title, vars));
        actions.clear();
    }

    protected void fill(ItemSpec filler) {
        if (filler == null) {
            return;
        }
        ItemStack item = filler.build();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, item);
            }
        }
    }

    protected void set(int slot, ItemStack item, Consumer<InventoryClickEvent> action) {
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, item);
        if (action == null) {
            actions.remove(slot);
        } else {
            actions.put(slot, action);
        }
    }

    public void click(InventoryClickEvent event) {
        Consumer<InventoryClickEvent> action = actions.get(event.getRawSlot());
        if (action != null) {
            action.accept(event);
        }
    }

    public void open() {
        SchedulerUtils.runForPlayer(plugin, viewer, () -> {
            if (viewer.isOnline()) {
                viewer.openInventory(inventory);
            }
        });
    }

    protected void close() {
        SchedulerUtils.runForPlayer(plugin, viewer, viewer::closeInventory);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
