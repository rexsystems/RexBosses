package me.rexsystems.rexBosses.hook;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

/**
 * Fills PlaceholderAPI placeholders in reward commands and messages when PlaceholderAPI is installed.
 */
public final class PapiBridge {

    private PapiBridge() {
    }

    public static boolean present() {
        return Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
    }

    public static String apply(OfflinePlayer player, String text) {
        if (text == null || !text.contains("%") || !present()) {
            return text;
        }
        try {
            return PlaceholderAPI.setPlaceholders(player, text);
        } catch (Throwable failure) {
            return text;
        }
    }
}
