package me.rexsystems.rexBosses.menu;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.api.BossSpawnEvent;
import me.rexsystems.rexBosses.boss.ActiveBoss;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.config.MenuSettings;
import me.rexsystems.rexBosses.storage.SqlStorage;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.ItemSpec;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.Numbers;
import me.rexsystems.rexBosses.util.TextParser;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Every boss with its status, the player's kills and quick links to the leaderboard and unclaimed loot.
 */
public final class BossesMenu extends Menu {

    private final int page;

    public BossesMenu(RexBosses plugin, Player viewer, int page) {
        super(plugin, viewer);
        this.page = Math.max(0, page);
        build();
    }

    public static void open(RexBosses plugin, Player player, int page) {
        new BossesMenu(plugin, player, page).open();
    }

    private void build() {
        MenuSettings menus = plugin.getConfigManager().menus();
        List<BossDefinition> bosses = new ArrayList<>(plugin.getConfigManager().bosses().values());
        int perPage = 45;
        int pages = Math.max(1, (bosses.size() + perPage - 1) / perPage);
        int current = Math.min(page, pages - 1);
        int shown = Math.min(perPage, Math.max(0, bosses.size() - current * perPage));
        int rows = Math.max(1, (shown + 8) / 9) + 1;
        create(rows, menus.bossesTitle(), Map.of());
        int nav = (rows - 1) * 9;

        for (int i = 0; i < shown; i++) {
            BossDefinition definition = bosses.get(current * perPage + i);
            set(i, icon(definition, menus), event -> onBossClick(definition, event.getClick()));
        }

        SqlStorage.BossStats total = plugin.storage().cachedTotal(viewer.getUniqueId());
        if (current > 0) {
            set(nav, menus.previous().build(), event -> BossesMenu.open(plugin, viewer, current - 1));
        }
        set(nav + 2, menus.topButton().build(), event -> TopMenu.open(plugin, viewer, null, SqlStorage.Metric.KILLS));
        set(nav + 4, menus.statsButton().build(MessageService.vars(
                "kills", Numbers.whole(total.kills()),
                "damage", Numbers.compact(total.damage()),
                "top", Numbers.whole(total.topDamage()))), null);
        set(nav + 6, menus.claimButton().build(MessageService.vars("count",
                String.valueOf(plugin.storage().cachedPendingCount(viewer.getUniqueId())))), event -> ClaimMenu.open(plugin, viewer));
        set(nav + 7, menus.close().build(), event -> close());
        if (current < pages - 1) {
            set(nav + 8, menus.next().build(), event -> BossesMenu.open(plugin, viewer, current + 1));
        }
        fill(menus.filler());
    }

    private ItemStack icon(BossDefinition definition, MenuSettings menus) {
        Map<String, String> vars = plugin.describe(definition, viewer);
        ItemStack item = definition.icon().build(vars);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(ItemSpec.noItalic(TextParser.parse(definition.displayName())));
            List<Component> lore = new ArrayList<>();
            for (String line : definition.description()) {
                lore.add(ItemSpec.noItalic(MessageService.format(line, vars)));
            }
            if (!definition.description().isEmpty()) {
                lore.add(Component.empty());
            }
            for (String line : menus.bossLore()) {
                lore.add(ItemSpec.noItalic(MessageService.format(line, vars)));
            }
            if (viewer.hasPermission("rexbosses.admin")) {
                lore.add(Component.empty());
                for (String line : menus.bossAdminLore()) {
                    lore.add(ItemSpec.noItalic(MessageService.format(line, vars)));
                }
            }
            meta.lore(lore);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }

    private void onBossClick(BossDefinition definition, ClickType click) {
        if (viewer.hasPermission("rexbosses.admin") && click == ClickType.SHIFT_LEFT) {
            close();
            plugin.bosses().spawn(definition, viewer.getLocation(), null, BossSpawnEvent.Cause.COMMAND, result -> {
                if (result.ok()) {
                    plugin.getConfigManager().messages().send(viewer, "spawned", "name", definition.displayName());
                } else {
                    plugin.getConfigManager().messages().send(viewer, result.error(), "name", definition.displayName(),
                            "max", String.valueOf(definition.spawn().maxAlive()));
                }
            });
            return;
        }
        if (viewer.hasPermission("rexbosses.admin") && click == ClickType.SHIFT_RIGHT) {
            plugin.giveEgg(viewer, definition, 1);
            return;
        }
        TopMenu.open(plugin, viewer, definition.id(), SqlStorage.Metric.DAMAGE);
    }
}
