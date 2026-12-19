package me.rexsystems.rexBosses.reward;

import java.util.Locale;

/**
 * Who a reward tier is for, read from its key in the boss file: {@code 1}, {@code 2-3}, {@code 4+}, {@code top-5},
 * {@code participants} or {@code last-hit}.
 */
public final class RewardTier {

    public enum Kind {
        RANK,
        PARTICIPANTS,
        LAST_HIT
    }

    private final String key;
    private final Kind kind;
    private final int from;
    private final int to;

    private RewardTier(String key, Kind kind, int from, int to) {
        this.key = key;
        this.kind = kind;
        this.from = from;
        this.to = to;
    }

    public static RewardTier parse(String rawKey) {
        if (rawKey == null) {
            return null;
        }
        String key = rawKey.trim().toLowerCase(Locale.ROOT).replace('_', '-').replace(" ", "");
        if (key.isEmpty()) {
            return null;
        }
        switch (key) {
            case "participants", "participant", "all", "everyone" -> {
                return new RewardTier(rawKey, Kind.PARTICIPANTS, 0, 0);
            }
            case "last-hit", "lasthit", "killer", "final-blow" -> {
                return new RewardTier(rawKey, Kind.LAST_HIT, 0, 0);
            }
            default -> {
            }
        }
        try {
            if (key.startsWith("top-") || key.startsWith("top")) {
                int n = Integer.parseInt(key.substring(key.startsWith("top-") ? 4 : 3));
                return n >= 1 ? new RewardTier(rawKey, Kind.RANK, 1, n) : null;
            }
            if (key.endsWith("+")) {
                int n = Integer.parseInt(key.substring(0, key.length() - 1));
                return n >= 1 ? new RewardTier(rawKey, Kind.RANK, n, Integer.MAX_VALUE) : null;
            }
            int dash = key.indexOf('-');
            if (dash > 0) {
                int a = Integer.parseInt(key.substring(0, dash));
                int b = Integer.parseInt(key.substring(dash + 1));
                if (a < 1 || b < a) {
                    return null;
                }
                return new RewardTier(rawKey, Kind.RANK, a, b);
            }
            int n = Integer.parseInt(key);
            return n >= 1 ? new RewardTier(rawKey, Kind.RANK, n, n) : null;
        } catch (NumberFormatException failure) {
            return null;
        }
    }

    /**
     * @param position    1-based damage place, or 0 when the player did not qualify as a participant
     * @param participant whether the player dealt enough damage to count
     * @param lastHit     whether the player dealt the killing blow
     */
    public boolean matches(int position, boolean participant, boolean lastHit) {
        return switch (kind) {
            case LAST_HIT -> lastHit;
            case PARTICIPANTS -> participant;
            case RANK -> participant && position >= from && position <= to;
        };
    }

    public String key() {
        return key;
    }

    public Kind kind() {
        return kind;
    }

    public int from() {
        return from;
    }

    public int to() {
        return to;
    }

    /**
     * Sort order for display: ranks first by their first place, then participants, then last hit.
     */
    public int order() {
        return switch (kind) {
            case RANK -> from;
            case PARTICIPANTS -> 100_000;
            case LAST_HIT -> 100_001;
        };
    }
}
