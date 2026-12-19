package me.rexsystems.rexBosses.reward;

import me.rexsystems.rexBosses.util.ItemSpec;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The rewards section of a boss file. A player gets every tier they match, so "1" plus "participants" plus
 * "last-hit" can all pay out to the same person.
 */
public record RewardTable(double minDamagePercent, List<Tier> tiers) {

    public static final RewardTable EMPTY = new RewardTable(0D, List.of());

    public record Item(ItemSpec item, double chance) {
    }

    public record Tier(RewardTier tier, String message, double money, int xp, List<String> commands, List<Item> items,
                       int rolls) {
    }

    public static RewardTable read(ConfigurationSection section, double defaultMinPercent, List<String> problems, String where) {
        if (section == null) {
            return new RewardTable(defaultMinPercent, List.of());
        }
        double minPercent = Math.max(0D, section.getDouble("min-damage-percent", defaultMinPercent));
        ConfigurationSection tiersSection = section.getConfigurationSection("tiers");
        List<Tier> tiers = new ArrayList<>();
        if (tiersSection != null) {
            for (String key : tiersSection.getKeys(false)) {
                RewardTier tier = RewardTier.parse(key);
                ConfigurationSection tierSection = tiersSection.getConfigurationSection(key);
                if (tier == null || tierSection == null) {
                    problems.add(where + ".tiers: bad tier '" + key + "' (use 1, 2-3, 4+, top-5, participants or last-hit)");
                    continue;
                }
                List<Item> items = new ArrayList<>();
                List<?> rawItems = tierSection.getList("items", List.of());
                ConfigurationSection itemsSection = tierSection.getConfigurationSection("items");
                if (itemsSection != null) {
                    for (String itemKey : itemsSection.getKeys(false)) {
                        ConfigurationSection itemSection = itemsSection.getConfigurationSection(itemKey);
                        ItemSpec spec = ItemSpec.read(itemSection, problems, where + ".tiers." + key + ".items." + itemKey);
                        if (spec != null) {
                            items.add(new Item(spec, chance(itemSection.getDouble("chance", 100D))));
                        }
                    }
                } else {
                    int index = 0;
                    for (Object raw : rawItems) {
                        index++;
                        if (raw instanceof java.util.Map<?, ?> map) {
                            org.bukkit.configuration.MemoryConfiguration holder = new org.bukkit.configuration.MemoryConfiguration();
                            ConfigurationSection itemSection = holder.createSection("item", map);
                            ItemSpec spec = ItemSpec.read(itemSection, problems, where + ".tiers." + key + ".items[" + index + "]");
                            if (spec != null) {
                                items.add(new Item(spec, chance(itemSection.getDouble("chance", 100D))));
                            }
                        } else if (raw != null) {
                            ItemSpec spec = ItemSpec.parse(raw.toString(), problems, where + ".tiers." + key + ".items[" + index + "]");
                            if (spec != null) {
                                items.add(new Item(spec, 100D));
                            }
                        }
                    }
                }
                tiers.add(new Tier(tier, tierSection.getString("message", ""),
                        Math.max(0D, tierSection.getDouble("money", 0D)),
                        Math.max(0, tierSection.getInt("xp", 0)),
                        List.copyOf(tierSection.getStringList("commands")),
                        List.copyOf(items),
                        Math.max(0, tierSection.getInt("rolls", 0))));
            }
        }
        tiers.sort(Comparator.comparingInt(tier -> tier.tier().order()));
        return new RewardTable(minPercent, List.copyOf(tiers));
    }

    private static double chance(double value) {
        return Math.max(0D, Math.min(100D, value));
    }

    public boolean isEmpty() {
        return tiers.isEmpty();
    }
}
