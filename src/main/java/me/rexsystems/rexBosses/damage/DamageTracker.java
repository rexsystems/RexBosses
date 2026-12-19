package me.rexsystems.rexBosses.damage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Keeps how much damage each player dealt to one boss. Methods are synchronized because the boss thread writes
 * while menus and placeholders read from others.
 */
public final class DamageTracker {

    private final Map<UUID, Entry> entries = new HashMap<>();
    private UUID lastHitter;
    private String lastHitterName;
    private double total;

    public synchronized void record(UUID player, String name, double amount, long timeMillis) {
        if (player == null || !(amount > 0D) || Double.isInfinite(amount)) {
            return;
        }
        Entry entry = entries.computeIfAbsent(player, id -> new Entry(id, timeMillis));
        entry.name = name == null ? entry.name : name;
        entry.damage += amount;
        entry.hits++;
        entry.lastHit = timeMillis;
        total += amount;
        lastHitter = player;
        lastHitterName = entry.name;
    }

    public synchronized double total() {
        return total;
    }

    public synchronized double damageOf(UUID player) {
        Entry entry = entries.get(player);
        return entry == null ? 0D : entry.damage;
    }

    public synchronized double percentOf(UUID player) {
        if (total <= 0D) {
            return 0D;
        }
        return damageOf(player) * 100D / total;
    }

    public synchronized UUID lastHitter() {
        return lastHitter;
    }

    public synchronized String lastHitterName() {
        return lastHitterName;
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized boolean isEmpty() {
        return entries.isEmpty();
    }

    /**
     * Highest damage first. Ties go to whoever hit first, so nobody can steal a place by matching damage late.
     */
    public synchronized List<Ranked> ranking() {
        List<Entry> sorted = new ArrayList<>(entries.values());
        sorted.sort(Comparator.comparingDouble((Entry entry) -> entry.damage).reversed()
                .thenComparingLong(entry -> entry.firstHit));
        List<Ranked> result = new ArrayList<>(sorted.size());
        int position = 1;
        for (Entry entry : sorted) {
            double percent = total <= 0D ? 0D : entry.damage * 100D / total;
            result.add(new Ranked(position++, entry.player, entry.name == null ? "?" : entry.name,
                    entry.damage, percent, entry.hits));
        }
        return result;
    }

    /**
     * 1-based place of a player, or 0 when they did no damage.
     */
    public synchronized int rankOf(UUID player) {
        for (Ranked ranked : ranking()) {
            if (ranked.player().equals(player)) {
                return ranked.position();
            }
        }
        return 0;
    }

    public synchronized void clear() {
        entries.clear();
        total = 0D;
        lastHitter = null;
        lastHitterName = null;
    }

    public record Ranked(int position, UUID player, String name, double damage, double percent, int hits) {
    }

    private static final class Entry {
        private final UUID player;
        private final long firstHit;
        private String name;
        private double damage;
        private int hits;
        private long lastHit;

        private Entry(UUID player, long firstHit) {
            this.player = player;
            this.firstHit = firstHit;
            this.lastHit = firstHit;
        }
    }
}
