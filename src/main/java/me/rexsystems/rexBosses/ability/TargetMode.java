package me.rexsystems.rexBosses.ability;

import java.util.Locale;

public enum TargetMode {
    /** Players closest to the boss. */
    NEAREST,
    /** Players furthest from the boss, good for punishing ranged players. */
    FARTHEST,
    /** Random players in range. */
    RANDOM,
    /** Every player in range. */
    ALL,
    /** Whoever the boss is attacking now. */
    TARGET,
    /** The players who dealt the most damage so far. */
    TOP_DAMAGE;

    public static TargetMode parse(String raw, TargetMode fallback) {
        if (raw == null) {
            return fallback;
        }
        String value = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        return switch (value) {
            case "CLOSEST" -> NEAREST;
            case "FURTHEST" -> FARTHEST;
            case "EVERYONE", "AREA" -> ALL;
            case "CURRENT", "AGGRO" -> TARGET;
            case "TOP", "TOP_DAMAGER", "MVP" -> TOP_DAMAGE;
            default -> {
                try {
                    yield TargetMode.valueOf(value);
                } catch (IllegalArgumentException failure) {
                    yield fallback;
                }
            }
        };
    }
}
