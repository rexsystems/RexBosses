package me.rexsystems.rexBosses.reward;

import me.rexsystems.rexBosses.RexBosses;
import me.rexsystems.rexBosses.api.BossDeathEvent;
import me.rexsystems.rexBosses.boss.ActiveBoss;
import me.rexsystems.rexBosses.boss.BossDefinition;
import me.rexsystems.rexBosses.config.Settings;
import me.rexsystems.rexBosses.damage.DamageTracker;
import me.rexsystems.rexBosses.hook.PapiBridge;
import me.rexsystems.rexBosses.hook.VaultHook;
import me.rexsystems.rexBosses.storage.SqlStorage;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.MessageService;
import me.rexsystems.rexBosses.util.Numbers;
import me.rexsystems.rexBosses.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Pays out a dead boss: tier rewards by damage place, stats, the death announcement and the last kill record.
 * Items that don't fit an inventory, and items for players who logged off, wait in {@code /boss claim}.
 */
public final class RewardService {

    private final RexBosses plugin;

    public RewardService(RexBosses plugin) {
        this.plugin = plugin;
    }

    public List<BossDeathEvent.Damager> payOut(ActiveBoss boss) {
        BossDefinition definition = boss.definition();
        RewardTable table = definition.rewards();
        DamageTracker tracker = boss.damage();
        List<DamageTracker.Ranked> ranking = tracker.ranking();
        UUID lastHit = tracker.lastHitter();
        long now = System.currentTimeMillis();
        long fightMillis = now - boss.spawnedAt();
        List<BossDeathEvent.Damager> result = new ArrayList<>();

        for (DamageTracker.Ranked ranked : ranking) {
            result.add(new BossDeathEvent.Damager(ranked.position(), ranked.player(), ranked.name(), ranked.damage(), ranked.percent()));
            boolean participant = ranked.percent() + 1e-9 >= table.minDamagePercent();
            boolean isLastHit = participant && ranked.player().equals(lastHit);
            plugin.storage().recordFight(ranked.player(), ranked.name(), definition.id(), ranked.damage(), participant,
                    participant && ranked.position() == 1, now);
            Map<String, String> vars = vars(boss, ranked);
            Player online = Bukkit.getPlayer(ranked.player());
            if (!participant) {
                if (online != null) {
                    SchedulerUtils.runForPlayer(plugin, online, () -> plugin.getConfigManager().messages()
                            .send(online, "reward-too-little", withMin(vars, table.minDamagePercent())));
                }
                continue;
            }
            List<ItemStack> loot = new ArrayList<>();
            List<String> lines = new ArrayList<>();
            int xp = 0;
            for (RewardTable.Tier tier : table.tiers()) {
                if (!tier.tier().matches(ranked.position(), true, isLastHit)) {
                    continue;
                }
                plugin.bosses().runCommands(tier.commands(), vars, online);
                if (tier.money() > 0) {
                    OfflinePlayer target = Bukkit.getOfflinePlayer(ranked.player());
                    double money = tier.money();
                    SchedulerUtils.runSync(plugin, () -> VaultHook.deposit(target, BigDecimal.valueOf(money)));
                }
                xp += tier.xp();
                loot.addAll(roll(tier, vars));
                if (!tier.message().isEmpty()) {
                    lines.add(tier.message());
                }
            }
            deliver(ranked, definition, online, loot, lines, xp, vars);
        }

        plugin.storage().saveLastKill(definition.id(), new SqlStorage.LastKill(now,
                tracker.lastHitterName(), ranking.isEmpty() ? null : ranking.get(0).name(),
                ranking.isEmpty() ? 0D : ranking.get(0).damage(), fightMillis));
        announceDeath(boss, ranking, fightMillis);
        return result;
    }

    private Map<String, String> withMin(Map<String, String> vars, double min) {
        Map<String, String> copy = new HashMap<>(vars);
        copy.put("min_percent", Numbers.decimal(min));
        return copy;
    }

    private Map<String, String> vars(ActiveBoss boss, DamageTracker.Ranked ranked) {
        Map<String, String> vars = new HashMap<>();
        vars.put("player", ranked.name());
        vars.put("uuid", ranked.player().toString());
        vars.put("boss", boss.id());
        vars.put("id", boss.id());
        vars.put("name", boss.definition().displayName());
        vars.put("boss_name", boss.definition().displayName());
        vars.put("rank", String.valueOf(ranked.position()));
        vars.put("position", String.valueOf(ranked.position()));
        vars.put("damage", Numbers.whole(ranked.damage()));
        vars.put("percent", Numbers.decimal(ranked.percent()));
        vars.put("hits", String.valueOf(ranked.hits()));
        return vars;
    }

    private List<ItemStack> roll(RewardTable.Tier tier, Map<String, String> vars) {
        List<ItemStack> loot = new ArrayList<>();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (tier.rolls() > 0 && !tier.items().isEmpty()) {
            List<RewardTable.Item> pool = new ArrayList<>(tier.items());
            for (int i = 0; i < tier.rolls() && !pool.isEmpty(); i++) {
                double total = 0D;
                for (RewardTable.Item item : pool) {
                    total += Math.max(0.0001D, item.chance());
                }
                double pick = random.nextDouble(total);
                RewardTable.Item chosen = pool.get(pool.size() - 1);
                for (RewardTable.Item item : pool) {
                    pick -= Math.max(0.0001D, item.chance());
                    if (pick <= 0) {
                        chosen = item;
                        break;
                    }
                }
                pool.remove(chosen);
                loot.addAll(chosen.item().buildStacks(vars));
            }
            return loot;
        }
        for (RewardTable.Item item : tier.items()) {
            if (item.chance() >= 100D || random.nextDouble(100D) < item.chance()) {
                loot.addAll(item.item().buildStacks(vars));
            }
        }
        return loot;
    }

    private void deliver(DamageTracker.Ranked ranked, BossDefinition definition, Player online, List<ItemStack> loot,
                         List<String> lines, int xp, Map<String, String> vars) {
        Settings settings = plugin.getConfigManager().settings();
        MessageService messages = plugin.getConfigManager().messages();
        if (online == null) {
            for (ItemStack item : loot) {
                plugin.storage().addPending(ranked.player(), definition.id(), item.serializeAsBytes());
            }
            return;
        }
        int finalXp = xp;
        SchedulerUtils.runForPlayer(plugin, online, () -> {
            messages.send(online, "reward-summary", vars);
            for (String line : lines) {
                online.sendMessage(MessageService.format(PapiBridge.apply(online, line), vars));
            }
            if (finalXp > 0) {
                online.giveExp(finalXp);
            }
            int stored = 0;
            for (ItemStack item : loot) {
                Map<Integer, ItemStack> leftovers = online.getInventory().addItem(item);
                for (ItemStack leftover : leftovers.values()) {
                    if (settings.overflowToClaim()) {
                        plugin.storage().addPending(ranked.player(), definition.id(), leftover.serializeAsBytes());
                        stored++;
                    } else {
                        online.getWorld().dropItemNaturally(online.getLocation(), leftover);
                    }
                }
            }
            if (stored > 0) {
                messages.send(online, "reward-stored", "count", String.valueOf(stored));
            }
        });
    }

    private void announceDeath(ActiveBoss boss, List<DamageTracker.Ranked> ranking, long fightMillis) {
        BossDefinition definition = boss.definition();
        if (!definition.spawn().announce()) {
            return;
        }
        MessageService messages = plugin.getConfigManager().messages();
        int show = plugin.getConfigManager().settings().deathTopLines();
        StringBuilder top = new StringBuilder();
        String lineFormat = messages.raw("death-top-line");
        for (int i = 0; i < Math.min(show, ranking.size()); i++) {
            DamageTracker.Ranked ranked = ranking.get(i);
            if (!top.isEmpty()) {
                top.append('\n');
            }
            top.append(MessageService.fill(lineFormat, MessageService.vars(
                    "position", String.valueOf(ranked.position()),
                    "player", ranked.name(),
                    "damage", Numbers.whole(ranked.damage()),
                    "percent", Numbers.decimal(ranked.percent()))));
        }
        if (ranking.isEmpty()) {
            top.append(messages.raw("death-top-empty"));
        }
        Map<String, String> vars = plugin.bosses().placeholders(boss);
        vars.put("top_lines", top.toString());
        vars.put("killer", boss.damage().lastHitterName() == null ? "-" : boss.damage().lastHitterName());
        vars.put("duration", Durations.format(Duration.ofMillis(fightMillis)));
        vars.put("players", String.valueOf(ranking.size()));
        if (definition.spawn().deathMessage().isEmpty()) {
            plugin.bosses().broadcast(boss, "boss-killed", vars);
        } else {
            plugin.bosses().broadcastLines(boss, definition.spawn().deathMessage(), vars);
        }
        Location location = boss.entity().getLocation();
        definition.spawn().deathSound().play(location);
        for (Player player : plugin.bosses().audience(boss)) {
            if (player.getWorld() != location.getWorld()) {
                definition.spawn().deathSound().play(player);
            }
        }
        plugin.bosses().runCommands(definition.spawn().deathCommands(), vars, null);
    }
}
