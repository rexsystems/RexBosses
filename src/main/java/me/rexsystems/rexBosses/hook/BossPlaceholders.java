package me.rexsystems.rexBosses.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.boss.ActiveBoss;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.storage.SqlStorage;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.Numbers;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * PlaceholderAPI placeholders. Everything reads from memory caches, so they are safe in scoreboards and holograms.
 * The full list is in docs/reference/placeholders.md.
 */
public final class BossPlaceholders extends PlaceholderExpansion {

    private final RexBosses plugin;

    public BossPlaceholders(RexBosses plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "rexbosses";
    }

    @Override
    public @NotNull String getAuthor() {
        return "RexSystems";
    }

    @Override
    @SuppressWarnings("deprecation")
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        String key = params.toLowerCase(Locale.ROOT);
        if (key.equals("active")) {
            return String.valueOf(plugin.bosses().active().size());
        }
        if (key.startsWith("top_")) {
            return top(key.substring(4));
        }
        for (String prefix : List.of("alive_", "health_", "max_health_", "percent_", "phase_", "next_seconds_", "next_",
                "last_", "fight_rank_", "fight_damage_", "fight_percent_")) {
            if (key.startsWith(prefix)) {
                BossDefinition definition = plugin.getConfigManager().boss(key.substring(prefix.length()));
                if (definition != null) {
                    return bossValue(prefix, definition, player);
                }
            }
        }
        if (player == null) {
            return "";
        }
        if (key.equals("pending")) {
            return String.valueOf(plugin.storage().cachedPendingCount(player.getUniqueId()));
        }
        for (String prefix : List.of("kills", "damage", "mvp")) {
            if (key.equals(prefix)) {
                return stat(prefix, plugin.storage().cachedTotal(player.getUniqueId()));
            }
            if (key.startsWith(prefix + "_")) {
                String boss = key.substring(prefix.length() + 1);
                SqlStorage.BossStats stats = plugin.storage().cachedStats(player.getUniqueId()).getOrDefault(boss, SqlStorage.BossStats.EMPTY);
                return stat(prefix, stats);
            }
        }
        return null;
    }

    private static String stat(String kind, SqlStorage.BossStats stats) {
        return switch (kind) {
            case "kills" -> String.valueOf(stats.kills());
            case "damage" -> Numbers.whole(stats.damage());
            default -> String.valueOf(stats.topDamage());
        };
    }

    private String bossValue(String prefix, BossDefinition definition, OfflinePlayer player) {
        List<ActiveBoss> alive = plugin.bosses().active(definition.id());
        ActiveBoss first = alive.isEmpty() ? null : alive.get(0);
        switch (prefix) {
            case "alive_" -> {
                return String.valueOf(alive.size());
            }
            case "health_" -> {
                return first == null ? "0" : Numbers.whole(Math.ceil(first.health()));
            }
            case "max_health_" -> {
                return Numbers.whole(definition.health());
            }
            case "percent_" -> {
                return first == null ? "0" : Numbers.decimal(first.percent());
            }
            case "phase_" -> {
                return first == null ? "0" : String.valueOf(first.phase() + 1);
            }
            case "next_", "next_seconds_" -> {
                Duration until = plugin.schedules().untilNext(definition.id());
                if (until == null) {
                    return prefix.equals("next_") ? plugin.getConfigManager().messages().raw("placeholder-no-schedule") : "-1";
                }
                return prefix.equals("next_") ? Durations.format(until) : String.valueOf(Math.max(0L, until.toSeconds()));
            }
            case "last_" -> {
                SqlStorage.LastKill kill = plugin.storage().lastKill(definition.id());
                return kill == null || kill.topName() == null ? "-" : kill.topName();
            }
            default -> {
                if (first == null || player == null) {
                    return "0";
                }
                return switch (prefix) {
                    case "fight_rank_" -> String.valueOf(first.damage().rankOf(player.getUniqueId()));
                    case "fight_damage_" -> Numbers.whole(first.damage().damageOf(player.getUniqueId()));
                    default -> Numbers.decimal(first.damage().percentOf(player.getUniqueId()));
                };
            }
        }
    }

    /**
     * {@code top_kills_1_name}, {@code top_frost_king_damage_3_value} and so on.
     */
    private String top(String rest) {
        String[] parts = rest.split("_");
        if (parts.length < 3) {
            return null;
        }
        String field = parts[parts.length - 1];
        int position = Numbers.parseInt(parts[parts.length - 2], -1);
        SqlStorage.Metric metric = SqlStorage.Metric.parse(parts[parts.length - 3], null);
        if (position < 1 || metric == null) {
            return null;
        }
        String boss = null;
        if (parts.length > 3) {
            boss = String.join("_", java.util.Arrays.copyOfRange(parts, 0, parts.length - 3));
            if (plugin.getConfigManager().boss(boss) == null) {
                return null;
            }
        }
        List<SqlStorage.TopEntry> entries = plugin.storage().cachedTop(boss, metric);
        if (position > entries.size()) {
            return field.equals("name") ? plugin.getConfigManager().messages().raw("placeholder-empty-name") : "0";
        }
        SqlStorage.TopEntry entry = entries.get(position - 1);
        return field.equals("name") ? entry.name()
                : metric == SqlStorage.Metric.DAMAGE ? Numbers.whole(entry.value()) : String.valueOf((long) entry.value());
    }

}
