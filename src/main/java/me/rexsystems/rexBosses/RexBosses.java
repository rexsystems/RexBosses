package me.rexsystems.rexBosses;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexBosses.arena.ArenaManager;
import me.rexsystems.rexBosses.boss.ActiveBoss;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.boss.BossManager;
import me.rexsystems.rexBosses.command.BossCommand;
import me.rexsystems.rexBosses.config.ConfigManager;
import me.rexsystems.rexBosses.config.Settings;
import me.rexsystems.rexBosses.hook.BossPlaceholders;
import me.rexsystems.rexBosses.hook.VaultHook;
import me.rexsystems.rexBosses.listener.BossListener;
import me.rexsystems.rexBosses.listener.PlayerListener;
import me.rexsystems.rexBosses.menu.MenuListener;
import me.rexsystems.rexBosses.reward.RewardService;
import me.rexsystems.rexBosses.schedule.ScheduleManager;
import me.rexsystems.rexBosses.storage.SqlStorage;
import me.rexsystems.rexBosses.storage.StorageService;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.Numbers;
import me.rexsystems.rexBosses.util.SchedulerUtils;
import org.bstats.bukkit.Metrics;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class RexBosses extends JavaPlugin {

    /**
     * bStats plugin ID. Left at 0 until the RexBosses page exists on bstats.org; metrics stay off while it is 0.
     */
    private static final int BSTATS_PLUGIN_ID = 36152;

    private ConfigManager configManager;
    private StorageService storage;
    private ArenaManager arenas;
    private BossManager bosses;
    private RewardService rewards;
    private ScheduleManager schedules;
    private PlayerListener playerListener;
    private final List<ScheduledTask> tasks = new ArrayList<>();

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        configManager.load();

        storage = new StorageService(createStorage(configManager.settings()), getLogger());
        storage.start().thenAccept(ok -> {
            if (ok) {
                for (Player player : getServer().getOnlinePlayers()) {
                    storage.loadPlayer(player.getUniqueId());
                }
                storage.refreshTops(configManager.bosses().keySet(), configManager.settings().leaderboardSize());
            }
        });

        arenas = new ArenaManager(new File(getDataFolder(), "arenas.yml"), getLogger());
        arenas.load();
        bosses = new BossManager(this);
        rewards = new RewardService(this);
        schedules = new ScheduleManager(this);
        schedules.reset();
        playerListener = new PlayerListener(this);

        getServer().getPluginManager().registerEvents(new BossListener(this), this);
        getServer().getPluginManager().registerEvents(playerListener, this);
        getServer().getPluginManager().registerEvents(new MenuListener(), this);

        BossCommand command = new BossCommand(this);
        PluginCommand pluginCommand = getCommand("rexbosses");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new BossPlaceholders(this).register();
        }

        tasks.add(SchedulerUtils.runSyncRepeating(this, schedules::tick, 20L, 20L));
        long refresh = configManager.settings().leaderboardRefreshTicks();
        tasks.add(SchedulerUtils.runSyncRepeating(this, () -> storage.refreshTops(configManager.bosses().keySet(),
                configManager.settings().leaderboardSize()), refresh, refresh));

        sweepLoadedWorlds();
        if (BSTATS_PLUGIN_ID > 0) {
            new Metrics(this, BSTATS_PLUGIN_ID);
        }
        SchedulerUtils.runSyncLater(this, () -> {
            if (!VaultHook.available()) {
                getLogger().info("No Vault economy found. Money rewards are skipped; items, XP and commands still work.");
            }
        }, 20L);
        getLogger().info("RexBosses enabled with " + configManager.bosses().size() + " bosses and "
                + arenas.all().size() + " arenas.");
    }

    private SqlStorage createStorage(Settings settings) {
        if (settings.storageType().equals("mysql") || settings.storageType().equals("mariadb")) {
            return SqlStorage.mysql(settings.mysqlHost(), settings.mysqlPort(), settings.mysqlDatabase(),
                    settings.mysqlUser(), settings.mysqlPassword(), settings.mysqlSsl(), settings.tablePrefix(), getLogger());
        }
        getDataFolder().mkdirs();
        return SqlStorage.sqlite(new File(getDataFolder(), "data.db").getAbsolutePath(), getLogger());
    }

    /**
     * Bosses are never saved with the world, but a crash can leave one behind. Paper lets us look now; on Folia the
     * chunk load listener does the same job.
     */
    private void sweepLoadedWorlds() {
        for (World world : getServer().getWorlds()) {
            try {
                bosses.sweep(world.getEntities());
            } catch (Throwable ignored) {
                // Folia: entities can't be listed from here.
            }
        }
    }

    @Override
    public void onDisable() {
        for (ScheduledTask task : tasks) {
            if (task != null) {
                task.cancel();
            }
        }
        tasks.clear();
        if (bosses != null) {
            bosses.endAll(BossManager.EndReason.SHUTDOWN);
        }
        if (storage != null) {
            storage.shutdown();
        }
        getLogger().info("RexBosses disabled.");
    }

    public void reloadPlugin() {
        configManager.load();
        arenas.load();
        schedules.reset();
        storage.refreshTops(configManager.bosses().keySet(), configManager.settings().leaderboardSize());
    }

    public void giveEgg(Player player, BossDefinition definition, int amount) {
        ItemStack egg = playerListener.createEgg(definition, amount);
        SchedulerUtils.runForPlayer(this, player, () -> {
            for (ItemStack leftover : player.getInventory().addItem(egg).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        });
    }

    /**
     * Placeholders that describe a boss for menus and chat: status, the viewer's stats and the last kill.
     */
    public Map<String, String> describe(BossDefinition definition, Player viewer) {
        MessageService messages = configManager.messages();
        Map<String, String> vars = MessageService.vars(
                "name", definition.displayName(),
                "boss_name", definition.displayName(),
                "id", definition.id(),
                "max_health", Numbers.whole(definition.health()),
                "type", definition.type().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '),
                "phases", String.valueOf(definition.phases().size() + 1),
                "abilities", String.valueOf(definition.abilities().size()),
                "status", me.rexsystems.rexBosses.menu.BossesMenuStatus.status(this, definition));
        SqlStorage.BossStats stats = viewer == null ? SqlStorage.BossStats.EMPTY
                : storage.cachedStats(viewer.getUniqueId()).getOrDefault(definition.id(), SqlStorage.BossStats.EMPTY);
        vars.put("kills", Numbers.whole(stats.kills()));
        vars.put("damage", Numbers.compact(stats.damage()));
        vars.put("top", Numbers.whole(stats.topDamage()));
        SqlStorage.LastKill last = storage.lastKill(definition.id());
        if (last == null || last.topName() == null) {
            vars.put("last_top", messages.raw("never-killed"));
            vars.put("last_ago", "-");
        } else {
            vars.put("last_top", last.topName());
            vars.put("last_ago", Durations.format(Duration.ofMillis(System.currentTimeMillis() - last.time())));
        }
        Duration until = schedules.untilNext(definition.id());
        vars.put("next", until == null ? messages.raw("placeholder-no-schedule") : Durations.format(until));
        List<ActiveBoss> alive = bosses.active(definition.id());
        vars.put("alive", String.valueOf(alive.size()));
        return vars;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public StorageService storage() {
        return storage;
    }

    public ArenaManager arenas() {
        return arenas;
    }

    public BossManager bosses() {
        return bosses;
    }

    public RewardService rewards() {
        return rewards;
    }

    public ScheduleManager schedules() {
        return schedules;
    }
}
