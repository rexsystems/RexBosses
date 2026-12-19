package me.rexsystems.rexBosses.arena;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public final class ArenaManager {

    private final File file;
    private final Logger logger;
    private final Map<String, Arena> arenas = new ConcurrentHashMap<>();

    public ArenaManager(File file, Logger logger) {
        this.file = file;
        this.logger = logger;
    }

    public void load() {
        arenas.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("arenas");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section == null || section.getString("world") == null) {
                continue;
            }
            String name = key.toLowerCase(Locale.ROOT);
            arenas.put(name, new Arena(name, section.getString("world"), section.getDouble("x"), section.getDouble("y"),
                    section.getDouble("z"), (float) section.getDouble("yaw"), (float) section.getDouble("pitch"),
                    Math.max(5D, section.getDouble("radius", 30D))));
        }
    }

    public synchronized void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(java.util.List.of(
                "RexBosses arenas. Make them in game with /boss arena create <name> <radius>."));
        for (Arena arena : arenas.values()) {
            String path = "arenas." + arena.name();
            yaml.set(path + ".world", arena.world());
            yaml.set(path + ".x", round(arena.x()));
            yaml.set(path + ".y", round(arena.y()));
            yaml.set(path + ".z", round(arena.z()));
            yaml.set(path + ".yaw", round(arena.yaw()));
            yaml.set(path + ".pitch", round(arena.pitch()));
            yaml.set(path + ".radius", arena.radius());
        }
        try {
            yaml.save(file);
        } catch (IOException failure) {
            logger.warning("Could not save arenas.yml: " + failure.getMessage());
        }
    }

    private static double round(double value) {
        return Math.round(value * 100D) / 100D;
    }

    public Arena get(String name) {
        return name == null ? null : arenas.get(name.toLowerCase(Locale.ROOT));
    }

    public Collection<Arena> all() {
        return arenas.values();
    }

    public void put(Arena arena) {
        arenas.put(arena.name().toLowerCase(Locale.ROOT), arena);
        save();
    }

    public boolean remove(String name) {
        boolean removed = arenas.remove(name.toLowerCase(Locale.ROOT)) != null;
        if (removed) {
            save();
        }
        return removed;
    }
}
