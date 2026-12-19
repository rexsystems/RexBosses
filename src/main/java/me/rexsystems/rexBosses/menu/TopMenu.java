package me.rexsystems.rexBosses.menu;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.config.MenuSettings;
import me.rexsystems.rexBosses.reward.RewardTable;
import me.rexsystems.rexBosses.reward.RewardTier;
import me.rexsystems.rexBosses.storage.SqlStorage;
import me.rexsystems.rexBosses.util.ItemSpec;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.Numbers;
import me.rexsystems.rexBosses.util.TextParser;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Leaderboard for one boss or for all bosses, with a card showing the boss's rewards.
 */
public final class TopMenu extends Menu {

    private static final int[] SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43};

    private final String bossId;
    private final SqlStorage.Metric metric;

    private TopMenu(RexBosses plugin, Player viewer, String bossId, SqlStorage.Metric metric, List<SqlStorage.TopEntry> entries) {
        super(plugin, viewer);
        this.bossId = bossId;
        this.metric = metric;
        build(entries);
    }

    public static void open(RexBosses plugin, Player player, String bossId, SqlStorage.Metric metric) {
        int size = Math.min(SLOTS.length, plugin.getConfigManager().settings().leaderboardSize());
        plugin.storage().top(bossId, metric, size).thenAccept(entries -> me.rexsystems.rexBosses.util.SchedulerUtils
                .runForPlayer(plugin, player, () -> new TopMenu(plugin, player, bossId, metric, entries).open()));
    }

    private String metricName(SqlStorage.Metric value) {
        return plugin.getConfigManager().messages().raw("metric-" + value.name().toLowerCase(java.util.Locale.ROOT));
    }

    private String format(double value) {
        return metric == SqlStorage.Metric.DAMAGE ? Numbers.compact(value) : Numbers.whole(value);
    }

    private void build(List<SqlStorage.TopEntry> entries) {
        MenuSettings menus = plugin.getConfigManager().menus();
        BossDefinition definition = plugin.getConfigManager().boss(bossId);
        String title = definition == null ? plugin.getConfigManager().messages().raw("all-bosses") : definition.displayName();
        create(6, menus.topTitle(), MessageService.vars("boss", title, "name", title));

        set(4, infoCard(definition), null);
        if (entries.isEmpty()) {
            set(22, ItemSpec.simple(Material.PAPER, plugin.getConfigManager().messages().raw("top-empty"), List.of()).build(), null);
        }
        for (int i = 0; i < Math.min(entries.size(), SLOTS.length); i++) {
            SqlStorage.TopEntry entry = entries.get(i);
            ItemStack head = menus.topEntry().build(MessageService.vars(
                    "position", String.valueOf(entry.position()),
                    "player", entry.name(),
                    "metric", metricName(metric),
                    "value", format(entry.value())));
            ItemMeta meta = head.getItemMeta();
            if (meta instanceof SkullMeta skull) {
                skull.setOwningPlayer(Bukkit.getOfflinePlayer(entry.player()));
                head.setItemMeta(skull);
            }
            set(SLOTS[i], head, null);
        }

        set(45, menus.previous().build(), event -> BossesMenu.open(plugin, viewer, 0));
        SqlStorage.Metric nextMetric = SqlStorage.Metric.values()[(metric.ordinal() + 1) % SqlStorage.Metric.values().length];
        set(49, menus.metric().build(MessageService.vars("metric", metricName(metric))),
                event -> TopMenu.open(plugin, viewer, bossId, nextMetric));
        set(53, menus.close().build(), event -> close());
        fill(menus.filler());
    }

    private ItemStack infoCard(BossDefinition definition) {
        MessageService messages = plugin.getConfigManager().messages();
        if (definition == null) {
            return ItemSpec.simple(Material.NETHER_STAR, messages.raw("all-bosses"),
                    List.of(messages.raw("all-bosses-lore"))).build();
        }
        Map<String, String> vars = plugin.describe(definition, viewer);
        ItemStack item = definition.icon().build(vars);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.displayName(ItemSpec.noItalic(TextParser.parse(definition.displayName())));
        List<Component> lore = new ArrayList<>();
        for (String line : messages.rawList("info-lore")) {
            lore.add(ItemSpec.noItalic(MessageService.format(line, vars)));
        }
        RewardTable rewards = definition.rewards();
        if (!rewards.isEmpty()) {
            lore.add(Component.empty());
            lore.add(ItemSpec.noItalic(MessageService.format(messages.raw("info-rewards-header"),
                    MessageService.vars("min_percent", Numbers.decimal(rewards.minDamagePercent())))));
            for (RewardTable.Tier tier : rewards.tiers()) {
                lore.add(ItemSpec.noItalic(MessageService.format(messages.raw("info-reward-line"),
                        MessageService.vars("tier", tierLabel(tier.tier(), rewards.minDamagePercent()),
                                "summary", summary(tier)))));
            }
        }
        meta.lore(lore);
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    private String tierLabel(RewardTier tier, double minPercent) {
        MessageService messages = plugin.getConfigManager().messages();
        return switch (tier.kind()) {
            case LAST_HIT -> messages.raw("tier-last-hit");
            case PARTICIPANTS -> MessageService.fill(messages.raw("tier-participants"),
                    MessageService.vars("min_percent", Numbers.decimal(minPercent)));
            case RANK -> tier.to() == Integer.MAX_VALUE ? "#" + tier.from() + "+"
                    : tier.from() == tier.to() ? "#" + tier.from() : "#" + tier.from() + "-" + tier.to();
        };
    }

    private String summary(RewardTable.Tier tier) {
        List<String> parts = new ArrayList<>();
        if (tier.money() > 0) {
            parts.add("$" + Numbers.compact(tier.money()));
        }
        if (tier.xp() > 0) {
            parts.add(Numbers.whole(tier.xp()) + " XP");
        }
        if (!tier.items().isEmpty()) {
            int count = tier.rolls() > 0 ? Math.min(tier.rolls(), tier.items().size()) : tier.items().size();
            parts.add(count + (count == 1 ? " item" : " items"));
        }
        if (!tier.commands().isEmpty()) {
            parts.add(plugin.getConfigManager().messages().raw("info-extra"));
        }
        return parts.isEmpty() ? "-" : String.join(", ", parts);
    }
}
