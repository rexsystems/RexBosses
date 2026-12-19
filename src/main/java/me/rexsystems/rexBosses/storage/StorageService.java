package me.rexsystems.rexBosses.storage;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs every database call on one background thread and keeps small caches so placeholders and menus never wait on
 * the database.
 */
public final class StorageService {

    private final SqlStorage storage;
    private final Logger logger;
    private final ExecutorService executor;
    private final Map<UUID, Map<String, SqlStorage.BossStats>> playerStats = new ConcurrentHashMap<>();
    private final Map<String, List<SqlStorage.TopEntry>> topCache = new ConcurrentHashMap<>();
    private final Map<String, SqlStorage.LastKill> lastKills = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> pendingCounts = new ConcurrentHashMap<>();
    private volatile boolean ready;

    public StorageService(SqlStorage storage, Logger logger) {
        this.storage = storage;
        this.logger = logger;
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "RexBosses-Storage");
            thread.setDaemon(true);
            return thread;
        });
    }

    public CompletableFuture<Boolean> start() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                storage.init();
                lastKills.putAll(storage.lastKills());
                ready = true;
                return true;
            } catch (Exception failure) {
                logger.log(Level.SEVERE, "Could not open the RexBosses database. Stats and unclaimed rewards will not be saved.", failure);
                return false;
            }
        }, executor);
    }

    public boolean ready() {
        return ready;
    }

    public SqlStorage.Dialect dialect() {
        return storage.dialect();
    }

    public void loadPlayer(UUID player) {
        run(() -> {
            playerStats.put(player, new ConcurrentHashMap<>(storage.loadStats(player)));
            pendingCounts.put(player, storage.pendingCount(player));
        });
    }

    public void unloadPlayer(UUID player) {
        playerStats.remove(player);
        pendingCounts.remove(player);
    }

    public void recordFight(UUID player, String name, String boss, double damage, boolean killed, boolean top, long time) {
        playerStats.computeIfPresent(player, (id, stats) -> {
            stats.merge(boss, new SqlStorage.BossStats(killed ? 1L : 0L, damage, top ? 1L : 0L, killed ? time : 0L),
                    SqlStorage.BossStats::plus);
            return stats;
        });
        run(() -> storage.recordFight(player, name, boss, damage, killed, top, time));
    }

    public void saveLastKill(String boss, SqlStorage.LastKill kill) {
        lastKills.put(boss, kill);
        run(() -> storage.saveLastKill(boss, kill));
    }

    public SqlStorage.LastKill lastKill(String boss) {
        return lastKills.get(boss);
    }

    /**
     * Cached stats of an online player. Empty when not loaded yet.
     */
    public Map<String, SqlStorage.BossStats> cachedStats(UUID player) {
        Map<String, SqlStorage.BossStats> stats = playerStats.get(player);
        return stats == null ? Collections.emptyMap() : stats;
    }

    public SqlStorage.BossStats cachedTotal(UUID player) {
        SqlStorage.BossStats total = SqlStorage.BossStats.EMPTY;
        for (SqlStorage.BossStats stats : cachedStats(player).values()) {
            total = total.plus(stats);
        }
        return total;
    }

    public CompletableFuture<Map<String, SqlStorage.BossStats>> stats(UUID player) {
        return supply(() -> storage.loadStats(player), Collections.emptyMap());
    }

    public CompletableFuture<List<SqlStorage.TopEntry>> top(String boss, SqlStorage.Metric metric, int limit) {
        return supply(() -> {
            List<SqlStorage.TopEntry> entries = storage.top(boss, metric, limit);
            topCache.put(cacheKey(boss, metric), entries);
            return entries;
        }, List.of());
    }

    /**
     * Last loaded leaderboard. Placeholders read this; {@link #refreshTops} keeps it fresh.
     */
    public List<SqlStorage.TopEntry> cachedTop(String boss, SqlStorage.Metric metric) {
        List<SqlStorage.TopEntry> entries = topCache.get(cacheKey(boss, metric));
        return entries == null ? List.of() : entries;
    }

    public void refreshTops(Iterable<String> bosses, int limit) {
        run(() -> {
            for (SqlStorage.Metric metric : SqlStorage.Metric.values()) {
                topCache.put(cacheKey(null, metric), storage.top(null, metric, limit));
                for (String boss : bosses) {
                    topCache.put(cacheKey(boss, metric), storage.top(boss, metric, limit));
                }
            }
        });
    }

    public void addPending(UUID player, String boss, byte[] item) {
        pendingCounts.merge(player, 1, Integer::sum);
        run(() -> storage.addPending(player, boss, item, System.currentTimeMillis()));
    }

    public CompletableFuture<List<SqlStorage.PendingItem>> pending(UUID player) {
        return supply(() -> storage.pending(player), List.of());
    }

    public int cachedPendingCount(UUID player) {
        return pendingCounts.getOrDefault(player, 0);
    }

    public CompletableFuture<Boolean> takePending(UUID player, long id) {
        return supply(() -> {
            boolean taken = storage.takePending(player, id);
            if (taken) {
                pendingCounts.computeIfPresent(player, (key, count) -> Math.max(0, count - 1));
            }
            return taken;
        }, false);
    }

    public CompletableFuture<Integer> resetStats(UUID player, String boss) {
        return supply(() -> {
            int removed = storage.resetStats(player, boss);
            topCache.clear();
            for (UUID online : playerStats.keySet()) {
                if (player == null || player.equals(online)) {
                    playerStats.put(online, new ConcurrentHashMap<>(storage.loadStats(online)));
                }
            }
            return removed;
        }, 0);
    }

    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                logger.warning("RexBosses storage took too long to finish; some stats may be lost.");
                executor.shutdownNow();
            }
        } catch (InterruptedException interrupted) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        storage.close();
    }

    private static String cacheKey(String boss, SqlStorage.Metric metric) {
        return (boss == null ? "*" : boss) + "|" + metric.name();
    }

    private void run(SqlTask task) {
        if (executor.isShutdown()) {
            return;
        }
        executor.execute(() -> {
            try {
                task.run();
            } catch (Exception failure) {
                logger.log(Level.WARNING, "RexBosses database call failed", failure);
            }
        });
    }

    private <T> CompletableFuture<T> supply(SqlSupplier<T> supplier, T fallback) {
        if (executor.isShutdown()) {
            return CompletableFuture.completedFuture(fallback);
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                return supplier.get();
            } catch (Exception failure) {
                logger.log(Level.WARNING, "RexBosses database call failed", failure);
                return fallback;
            }
        }, executor);
    }

    @FunctionalInterface
    private interface SqlTask {
        void run() throws Exception;
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {
        T get() throws Exception;
    }
}
