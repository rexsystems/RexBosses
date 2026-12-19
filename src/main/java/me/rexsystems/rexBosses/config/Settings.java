package me.rexsystems.rexBosses.config;

import me.rexsystems.rexBosses.util.Durations;
import org.bukkit.configuration.file.FileConfiguration;

import java.time.Duration;
import java.time.ZoneId;
import java.util.Locale;
import java.util.logging.Logger;

public record Settings(
        String storageType,
        String mysqlHost,
        int mysqlPort,
        String mysqlDatabase,
        String mysqlUser,
        String mysqlPassword,
        boolean mysqlSsl,
        String tablePrefix,
        ZoneId zone,
        long tickRate,
        int maxActive,
        boolean ignoreCreative,
        boolean arenaOnlyDamage,
        boolean countPets,
        double minDamagePercent,
        boolean overflowToClaim,
        int deathTopLines,
        double announceRange,
        int leaderboardSize,
        long leaderboardRefreshTicks,
        boolean antiCheese,
        long stuckTicks,
        String antiCheeseAction,
        boolean blockDamage,
        boolean preventMinionTeamDamage) {

    public static Settings read(FileConfiguration config, Logger logger) {
        String zoneName = config.getString("schedule.timezone", "server");
        ZoneId zone = ZoneId.systemDefault();
        if (zoneName != null && !zoneName.isBlank() && !zoneName.equalsIgnoreCase("server")) {
            try {
                zone = ZoneId.of(zoneName.trim());
            } catch (Exception failure) {
                logger.warning("schedule.timezone '" + zoneName + "' is not a time zone (try Europe/Bucharest); using the server's.");
            }
        }
        return new Settings(
                config.getString("storage.type", "sqlite").toLowerCase(Locale.ROOT),
                config.getString("storage.mysql.host", "localhost"),
                config.getInt("storage.mysql.port", 3306),
                config.getString("storage.mysql.database", "minecraft"),
                config.getString("storage.mysql.username", "root"),
                config.getString("storage.mysql.password", ""),
                config.getBoolean("storage.mysql.ssl", false),
                config.getString("storage.mysql.table-prefix", "rexbosses_"),
                zone,
                Math.max(2L, Math.min(40L, config.getLong("bosses.tick-rate", 10L))),
                Math.max(1, config.getInt("bosses.max-active", 10)),
                config.getBoolean("damage.ignore-creative", true),
                config.getBoolean("damage.arena-only", true),
                config.getBoolean("damage.count-pets", true),
                Math.max(0D, config.getDouble("rewards.min-damage-percent", 3D)),
                !"drop".equalsIgnoreCase(config.getString("rewards.full-inventory", "claim")),
                Math.max(0, config.getInt("rewards.death-message-top", 3)),
                config.getDouble("bosses.announce-range", -1D),
                Math.max(3, Math.min(45, config.getInt("leaderboard.size", 10))),
                Math.max(200L, Durations.ticks(Durations.parse(config.getString("leaderboard.refresh", "60s"), Duration.ofSeconds(60)))),
                config.getBoolean("anti-cheese.enabled", true),
                Math.max(60L, Durations.ticks(Durations.parse(config.getString("anti-cheese.stuck-time", "8s"), Duration.ofSeconds(8)))),
                config.getString("anti-cheese.action", "TELEPORT").toUpperCase(Locale.ROOT),
                config.getBoolean("bosses.block-damage", false),
                config.getBoolean("bosses.minions-friendly", true));
    }
}
