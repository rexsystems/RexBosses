package me.rexsystems.rexBosses.config;

import me.rexsystems.rexBosses.util.ItemSpec;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * Titles, filler and button items of the menus.
 */
public record MenuSettings(String bossesTitle, String topTitle, String claimTitle, String infoTitle, ItemSpec filler,
                           List<String> bossLore, List<String> bossAdminLore, ItemSpec previous, ItemSpec next,
                           ItemSpec close, ItemSpec claimAll, ItemSpec metric, ItemSpec topEntry, ItemSpec claimButton,
                           ItemSpec topButton, ItemSpec statsButton) {

    public static MenuSettings read(ConfigurationSection section) {
        if (section == null) {
            section = new MemoryConfiguration();
        }
        List<String> ignored = new ArrayList<>();
        return new MenuSettings(
                section.getString("bosses-title", "<dark_gray>Bosses"),
                section.getString("top-title", "<dark_gray>Boss leaderboard <gray>({boss})"),
                section.getString("claim-title", "<dark_gray>Unclaimed boss loot"),
                section.getString("info-title", "<dark_gray>{name}"),
                item(section, "filler", ignored, Material.GRAY_STAINED_GLASS_PANE, " ", List.of()),
                section.isList("boss-lore") ? section.getStringList("boss-lore") : List.of(
                        "<gray>Health: <white>{max_health} ❤",
                        "<gray>Status: {status}",
                        "<gray>Your kills: <white>{kills}",
                        "<gray>Last killed by: <white>{last_top}",
                        "",
                        "<yellow>Click</yellow> <gray>to see rewards and top players"),
                section.isList("boss-admin-lore") ? section.getStringList("boss-admin-lore") : List.of(
                        "<red>Shift left click</red> <gray>to spawn here",
                        "<red>Shift right click</red> <gray>to get a spawn egg"),
                item(section, "previous", ignored, Material.ARROW, "<yellow>Previous page", List.of()),
                item(section, "next", ignored, Material.ARROW, "<yellow>Next page", List.of()),
                item(section, "close", ignored, Material.BARRIER, "<red>Close", List.of()),
                item(section, "claim-all", ignored, Material.HOPPER, "<green><bold>Claim all",
                        List.of("<gray>Moves every item that fits", "<gray>into your inventory.")),
                item(section, "metric", ignored, Material.COMPARATOR, "<yellow>Sorted by: <white>{metric}",
                        List.of("<gray>Click to sort by kills,", "<gray>damage or first places.")),
                item(section, "top-entry", ignored, Material.PLAYER_HEAD, "<gold>#{position} <white>{player}",
                        List.of("<gray>{metric}: <yellow>{value}")),
                item(section, "claim-button", ignored, Material.CHEST, "<green>Unclaimed loot",
                        List.of("<gray>Items that didn't fit your", "<gray>inventory: <white>{count}", "", "<yellow>Click to open")),
                item(section, "top-button", ignored, Material.GOLDEN_HELMET, "<gold>Leaderboard",
                        List.of("<gray>Best boss hunters", "", "<yellow>Click to open")),
                item(section, "stats-button", ignored, Material.BOOK, "<aqua>Your stats",
                        List.of("<gray>Kills: <white>{kills}", "<gray>Damage dealt: <white>{damage}",
                                "<gray>First places: <white>{top}")));
    }

    private static ItemSpec item(ConfigurationSection section, String path, List<String> problems, Material material,
                                 String name, List<String> lore) {
        ConfigurationSection items = section.getConfigurationSection("items");
        if (items != null && items.isConfigurationSection(path)) {
            ItemSpec spec = ItemSpec.read(items.getConfigurationSection(path), problems, "menus.items." + path);
            if (spec != null) {
                return spec;
            }
        }
        return ItemSpec.simple(material, name, lore);
    }
}
