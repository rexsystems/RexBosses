package me.rexsystems.rexBosses.config;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.boss.BossLoader;
import me.rexsystems.rexBosses.util.MessageService;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConfigManager {

    private static final List<String> EXAMPLES = List.of("frost_king.yml", "infernal_golem.yml", "shadow_reaper.yml");

    private final RexBosses plugin;
    private final MessageService messages = new MessageService();
    private Settings settings;
    private MenuSettings menus;
    private volatile Map<String, BossDefinition> bosses = Collections.emptyMap();

    public ConfigManager(RexBosses plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        new ConfigAutoUpdater(plugin).update();
        plugin.reloadConfig();
        settings = Settings.read(plugin.getConfig(), plugin.getLogger());
        menus = MenuSettings.read(plugin.getConfig().getConfigurationSection("menus"));
        messages.load(plugin.getConfig().getConfigurationSection("messages"));
        loadBosses();
    }

    private void loadBosses() {
        File folder = new File(plugin.getDataFolder(), "bosses");
        if (!folder.exists() && folder.mkdirs()) {
            for (String example : EXAMPLES) {
                plugin.saveResource("bosses/" + example, false);
            }
        }
        BossLoader loader = new BossLoader(plugin.getLogger(), settings.minDamagePercent(), settings.zone());
        bosses = Collections.unmodifiableMap(new LinkedHashMap<>(loader.loadAll(folder)));
    }

    public Settings settings() {
        return settings;
    }

    public MenuSettings menus() {
        return menus;
    }

    public MessageService messages() {
        return messages;
    }

    public Map<String, BossDefinition> bosses() {
        return bosses;
    }

    public BossDefinition boss(String id) {
        return id == null ? null : bosses.get(id.toLowerCase(java.util.Locale.ROOT));
    }
}
