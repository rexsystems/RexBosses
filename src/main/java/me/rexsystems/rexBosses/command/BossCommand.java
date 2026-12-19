package me.rexsystems.rexBosses.command;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.api.BossSpawnEvent;
import me.rexsystems.rexBosses.arena.Arena;
import me.rexsystems.rexBosses.boss.ActiveBoss;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.boss.BossManager;
import me.rexsystems.rexBosses.menu.BossesMenu;
import me.rexsystems.rexBosses.menu.ClaimMenu;
import me.rexsystems.rexBosses.menu.TopMenu;
import me.rexsystems.rexBosses.storage.SqlStorage;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.Numbers;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public final class BossCommand implements CommandExecutor, TabCompleter {

    private static final List<String> PLAYER_SUBS = List.of("help", "menu", "list", "info", "top", "stats", "claim", "next");
    private static final List<String> ADMIN_SUBS = List.of("spawn", "kill", "egg", "active", "arena", "reload", "resetstats");
    private static final List<String> ARENA_SUBS = List.of("create", "delete", "list", "tp", "radius");

    private final RexBosses plugin;

    public BossCommand(RexBosses plugin) {
        this.plugin = plugin;
    }

    private MessageService messages() {
        return plugin.getConfigManager().messages();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                if (!check(sender, "rexbosses.use")) {
                    return true;
                }
                BossesMenu.open(plugin, player, 0);
            } else {
                help(sender, label);
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help", "?" -> help(sender, label);
            case "menu", "gui" -> {
                Player player = player(sender);
                if (player != null && check(sender, "rexbosses.use")) {
                    BossesMenu.open(plugin, player, 0);
                }
            }
            case "list" -> {
                if (check(sender, "rexbosses.use")) {
                    list(sender);
                }
            }
            case "info" -> {
                if (check(sender, "rexbosses.use")) {
                    info(sender, args);
                }
            }
            case "top", "leaderboard" -> {
                if (check(sender, "rexbosses.top")) {
                    top(sender, args);
                }
            }
            case "stats" -> {
                if (check(sender, "rexbosses.use")) {
                    stats(sender, args);
                }
            }
            case "claim" -> {
                Player player = player(sender);
                if (player != null && check(sender, "rexbosses.claim")) {
                    ClaimMenu.open(plugin, player);
                }
            }
            case "next", "schedule" -> {
                if (check(sender, "rexbosses.use")) {
                    next(sender);
                }
            }
            case "spawn" -> {
                if (check(sender, "rexbosses.admin.spawn")) {
                    spawn(sender, args);
                }
            }
            case "kill", "despawn" -> {
                if (check(sender, "rexbosses.admin.kill")) {
                    kill(sender, args);
                }
            }
            case "egg", "give" -> {
                if (check(sender, "rexbosses.admin.egg")) {
                    egg(sender, args);
                }
            }
            case "active" -> {
                if (check(sender, "rexbosses.admin")) {
                    active(sender);
                }
            }
            case "arena" -> {
                if (check(sender, "rexbosses.admin.arena")) {
                    arena(sender, args);
                }
            }
            case "reload" -> {
                if (check(sender, "rexbosses.admin.reload")) {
                    plugin.reloadPlugin();
                    messages().send(sender, "reloaded", "count", String.valueOf(plugin.getConfigManager().bosses().size()));
                }
            }
            case "resetstats" -> {
                if (check(sender, "rexbosses.admin.reset")) {
                    resetStats(sender, args);
                }
            }
            default -> messages().send(sender, "unknown-command", "label", label);
        }
        return true;
    }

    private boolean check(CommandSender sender, String permission) {
        if (sender.hasPermission(permission) || sender.hasPermission("rexbosses.admin")) {
            return true;
        }
        messages().send(sender, "no-permission");
        return false;
    }

    private Player player(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        messages().send(sender, "players-only");
        return null;
    }

    private BossDefinition boss(CommandSender sender, String id) {
        BossDefinition definition = plugin.getConfigManager().boss(id);
        if (definition == null) {
            messages().send(sender, "unknown-boss", "boss", id);
        }
        return definition;
    }

    private void help(CommandSender sender, String label) {
        messages().send(sender, "help", "label", label);
        if (sender.hasPermission("rexbosses.admin")) {
            messages().send(sender, "help-admin", "label", label);
        }
    }

    private void list(CommandSender sender) {
        messages().send(sender, "list-header", "count", String.valueOf(plugin.getConfigManager().bosses().size()));
        Player player = sender instanceof Player p ? p : null;
        for (BossDefinition definition : plugin.getConfigManager().bosses().values()) {
            messages().send(sender, "list-line", plugin.describe(definition, player));
        }
    }

    private void info(CommandSender sender, String[] args) {
        if (args.length < 2) {
            messages().send(sender, "usage", "usage", "/boss info <boss>");
            return;
        }
        BossDefinition definition = boss(sender, args[1]);
        if (definition == null) {
            return;
        }
        Map<String, String> vars = plugin.describe(definition, sender instanceof Player p ? p : null);
        messages().send(sender, "info", vars);
    }

    private void top(CommandSender sender, String[] args) {
        String bossId = null;
        SqlStorage.Metric metric = SqlStorage.Metric.KILLS;
        for (int i = 1; i < args.length; i++) {
            SqlStorage.Metric parsed = SqlStorage.Metric.parse(args[i], null);
            if (parsed != null) {
                metric = parsed;
            } else if (!args[i].equalsIgnoreCase("all")) {
                BossDefinition definition = boss(sender, args[i]);
                if (definition == null) {
                    return;
                }
                bossId = definition.id();
            }
        }
        if (sender instanceof Player player) {
            TopMenu.open(plugin, player, bossId, metric);
            return;
        }
        String finalBoss = bossId;
        SqlStorage.Metric finalMetric = metric;
        plugin.storage().top(bossId, metric, plugin.getConfigManager().settings().leaderboardSize()).thenAccept(entries -> {
            messages().send(sender, "top-header", "boss", finalBoss == null ? "all" : finalBoss,
                    "metric", messages().raw("metric-" + finalMetric.name().toLowerCase(Locale.ROOT)));
            for (SqlStorage.TopEntry entry : entries) {
                messages().send(sender, "top-line", "position", String.valueOf(entry.position()), "player", entry.name(),
                        "value", finalMetric == SqlStorage.Metric.DAMAGE ? Numbers.whole(entry.value()) : String.valueOf((long) entry.value()));
            }
        });
    }

    @SuppressWarnings("deprecation")
    private void stats(CommandSender sender, String[] args) {
        OfflinePlayer target;
        if (args.length >= 2) {
            if (!sender.hasPermission("rexbosses.stats.others") && !sender.hasPermission("rexbosses.admin")) {
                messages().send(sender, "no-permission");
                return;
            }
            Player online = Bukkit.getPlayerExact(args[1]);
            target = online != null ? online : Bukkit.getOfflinePlayerIfCached(args[1]);
            if (target == null) {
                messages().send(sender, "unknown-player", "player", args[1]);
                return;
            }
        } else {
            Player player = player(sender);
            if (player == null) {
                return;
            }
            target = player;
        }
        String name = target.getName() == null ? args.length >= 2 ? args[1] : "?" : target.getName();
        UUID id = target.getUniqueId();
        plugin.storage().stats(id).thenAccept(stats -> {
            SqlStorage.BossStats total = SqlStorage.BossStats.EMPTY;
            for (SqlStorage.BossStats value : stats.values()) {
                total = total.plus(value);
            }
            messages().send(sender, "stats-header", "player", name, "kills", Numbers.whole(total.kills()),
                    "damage", Numbers.whole(total.damage()), "top", Numbers.whole(total.topDamage()));
            for (Map.Entry<String, SqlStorage.BossStats> entry : stats.entrySet()) {
                BossDefinition definition = plugin.getConfigManager().boss(entry.getKey());
                messages().send(sender, "stats-line", "name", definition == null ? entry.getKey() : definition.displayName(),
                        "kills", Numbers.whole(entry.getValue().kills()), "damage", Numbers.whole(entry.getValue().damage()),
                        "top", Numbers.whole(entry.getValue().topDamage()));
            }
        });
    }

    private void next(CommandSender sender) {
        Map<String, Instant> all = plugin.schedules().all();
        if (all.isEmpty()) {
            messages().send(sender, "next-none");
            return;
        }
        messages().send(sender, "next-header");
        all.entrySet().stream().sorted(Map.Entry.comparingByValue()).forEach(entry -> {
            BossDefinition definition = plugin.getConfigManager().boss(entry.getKey());
            if (definition != null) {
                messages().send(sender, "next-line", "name", definition.displayName(),
                        "time", Durations.format(Duration.between(Instant.now(), entry.getValue())),
                        "arena", definition.schedule().arena() == null ? "-" : definition.schedule().arena());
            }
        });
    }

    private void spawn(CommandSender sender, String[] args) {
        if (args.length < 2) {
            messages().send(sender, "usage", "usage", "/boss spawn <boss> [arena]");
            return;
        }
        BossDefinition definition = boss(sender, args[1]);
        if (definition == null) {
            return;
        }
        Arena arena = null;
        Location location;
        String arenaName = args.length >= 3 ? args[2] : definition.spawn().arena();
        if (args.length >= 3 || (!(sender instanceof Player) && arenaName != null)) {
            arena = plugin.arenas().get(arenaName);
            if (arena == null || arena.location() == null) {
                messages().send(sender, "unknown-arena", "arena", String.valueOf(arenaName));
                return;
            }
            location = arena.location();
        } else if (sender instanceof Player player) {
            location = player.getLocation();
        } else {
            messages().send(sender, "usage", "usage", "/boss spawn <boss> <arena>");
            return;
        }
        Arena finalArena = arena;
        plugin.bosses().spawn(definition, location, finalArena, BossSpawnEvent.Cause.COMMAND, result -> {
            if (result.ok()) {
                messages().send(sender, "spawned", "name", definition.displayName());
            } else {
                messages().send(sender, result.error(), "name", definition.displayName(),
                        "max", String.valueOf(definition.spawn().maxAlive()));
            }
        });
    }

    private void kill(CommandSender sender, String[] args) {
        if (args.length < 2) {
            messages().send(sender, "usage", "usage", "/boss kill <boss|all>");
            return;
        }
        List<ActiveBoss> targets;
        if (args[1].equalsIgnoreCase("all")) {
            targets = new ArrayList<>(plugin.bosses().active());
        } else {
            BossDefinition definition = boss(sender, args[1]);
            if (definition == null) {
                return;
            }
            targets = plugin.bosses().active(definition.id());
        }
        for (ActiveBoss boss : targets) {
            plugin.bosses().end(boss, BossManager.EndReason.ADMIN);
        }
        messages().send(sender, "killed", "count", String.valueOf(targets.size()));
    }

    private void egg(CommandSender sender, String[] args) {
        if (args.length < 2) {
            messages().send(sender, "usage", "usage", "/boss egg <boss> [player] [amount]");
            return;
        }
        BossDefinition definition = boss(sender, args[1]);
        if (definition == null) {
            return;
        }
        Player target;
        if (args.length >= 3) {
            target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                messages().send(sender, "unknown-player", "player", args[2]);
                return;
            }
        } else {
            target = player(sender);
            if (target == null) {
                return;
            }
        }
        int amount = args.length >= 4 ? Math.max(1, Math.min(64, Numbers.parseInt(args[3], 1))) : 1;
        plugin.giveEgg(target, definition, amount);
        messages().send(sender, "egg-given", "player", target.getName(), "amount", String.valueOf(amount),
                "name", definition.displayName());
    }

    private void active(CommandSender sender) {
        if (plugin.bosses().active().isEmpty()) {
            messages().send(sender, "active-none");
            return;
        }
        for (ActiveBoss boss : plugin.bosses().active()) {
            Map<String, String> vars = plugin.bosses().placeholders(boss);
            vars.put("players", String.valueOf(boss.damage().size()));
            vars.put("age", Durations.format(Duration.ofMillis(System.currentTimeMillis() - boss.spawnedAt())));
            messages().send(sender, "active-line", vars);
        }
    }

    private void arena(CommandSender sender, String[] args) {
        if (args.length < 2) {
            messages().send(sender, "usage", "usage", "/boss arena <create|delete|list|tp|radius>");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "list" -> {
                if (plugin.arenas().all().isEmpty()) {
                    messages().send(sender, "arena-none");
                    return;
                }
                for (Arena arena : plugin.arenas().all()) {
                    messages().send(sender, "arena-line", "arena", arena.name(), "world", arena.world(),
                            "x", String.valueOf((int) arena.x()), "y", String.valueOf((int) arena.y()),
                            "z", String.valueOf((int) arena.z()), "radius", Numbers.decimal(arena.radius()));
                }
            }
            case "create" -> {
                Player player = player(sender);
                if (player == null) {
                    return;
                }
                if (args.length < 3 || !args[2].matches("[A-Za-z0-9_\\-]+")) {
                    messages().send(sender, "usage", "usage", "/boss arena create <name> [radius]");
                    return;
                }
                double radius = args.length >= 4 ? Math.max(5D, Numbers.parseDouble(args[3], 30D)) : 30D;
                Arena arena = Arena.at(args[2].toLowerCase(Locale.ROOT), player.getLocation(), radius);
                plugin.arenas().put(arena);
                messages().send(sender, "arena-created", "arena", arena.name(), "radius", Numbers.decimal(radius));
            }
            case "delete", "remove" -> {
                if (args.length < 3) {
                    messages().send(sender, "usage", "usage", "/boss arena delete <name>");
                    return;
                }
                if (plugin.arenas().remove(args[2])) {
                    messages().send(sender, "arena-deleted", "arena", args[2]);
                } else {
                    messages().send(sender, "unknown-arena", "arena", args[2]);
                }
            }
            case "tp", "teleport" -> {
                Player player = player(sender);
                if (player == null || args.length < 3) {
                    return;
                }
                Arena arena = plugin.arenas().get(args[2]);
                if (arena == null || arena.location() == null) {
                    messages().send(sender, "unknown-arena", "arena", args[2]);
                    return;
                }
                player.teleportAsync(arena.location());
            }
            case "radius" -> {
                if (args.length < 4) {
                    messages().send(sender, "usage", "usage", "/boss arena radius <name> <radius>");
                    return;
                }
                Arena arena = plugin.arenas().get(args[2]);
                if (arena == null) {
                    messages().send(sender, "unknown-arena", "arena", args[2]);
                    return;
                }
                double radius = Math.max(5D, Numbers.parseDouble(args[3], arena.radius()));
                plugin.arenas().put(arena.withRadius(radius));
                messages().send(sender, "arena-radius", "arena", arena.name(), "radius", Numbers.decimal(radius));
            }
            default -> messages().send(sender, "usage", "usage", "/boss arena <create|delete|list|tp|radius>");
        }
    }

    @SuppressWarnings("deprecation")
    private void resetStats(CommandSender sender, String[] args) {
        if (args.length < 2) {
            messages().send(sender, "usage", "usage", "/boss resetstats <player|all> [boss] confirm");
            return;
        }
        boolean confirmed = args[args.length - 1].equalsIgnoreCase("confirm");
        if (!confirmed) {
            messages().send(sender, "reset-confirm", "command", "/boss " + String.join(" ", args) + " confirm");
            return;
        }
        UUID player = null;
        if (!args[1].equalsIgnoreCase("all")) {
            OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (target == null) {
                messages().send(sender, "unknown-player", "player", args[1]);
                return;
            }
            player = target.getUniqueId();
        }
        String boss = args.length >= 4 ? args[2].toLowerCase(Locale.ROOT) : null;
        plugin.storage().resetStats(player, boss).thenAccept(removed ->
                messages().send(sender, "reset-done", "count", String.valueOf(removed)));
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> options = new ArrayList<>();
        boolean admin = sender.hasPermission("rexbosses.admin");
        if (args.length == 1) {
            options.addAll(PLAYER_SUBS);
            if (admin) {
                options.addAll(ADMIN_SUBS);
            }
        } else if (args.length == 2) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "info", "spawn", "egg", "give" -> options.addAll(plugin.getConfigManager().bosses().keySet());
                case "kill", "despawn" -> {
                    options.add("all");
                    options.addAll(plugin.getConfigManager().bosses().keySet());
                }
                case "top", "leaderboard" -> {
                    options.add("all");
                    options.addAll(plugin.getConfigManager().bosses().keySet());
                    options.addAll(List.of("kills", "damage", "mvp"));
                }
                case "arena" -> options.addAll(ARENA_SUBS);
                case "stats", "resetstats" -> {
                    if (args[0].equalsIgnoreCase("resetstats")) {
                        options.add("all");
                    }
                    Bukkit.getOnlinePlayers().forEach(player -> options.add(player.getName()));
                }
                default -> {
                }
            }
        } else if (args.length == 3) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "spawn" -> plugin.arenas().all().forEach(arena -> options.add(arena.name()));
                case "egg", "give" -> Bukkit.getOnlinePlayers().forEach(player -> options.add(player.getName()));
                case "top", "leaderboard" -> options.addAll(List.of("kills", "damage", "mvp"));
                case "arena" -> {
                    if (!args[1].equalsIgnoreCase("create")) {
                        plugin.arenas().all().forEach(arena -> options.add(arena.name()));
                    }
                }
                case "resetstats" -> {
                    options.addAll(plugin.getConfigManager().bosses().keySet());
                    options.add("confirm");
                }
                default -> {
                }
            }
        } else if (args.length == 4 && args[0].equalsIgnoreCase("resetstats")) {
            options.add("confirm");
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).distinct()
                .collect(Collectors.toList());
    }
}
