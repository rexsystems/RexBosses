package me.rexsystems.rexBosses.util;

import java.time.Duration;
import java.util.Locale;

/**
 * Reads and writes short durations like {@code 90}, {@code 45s}, {@code 10m}, {@code 1h30m} or {@code 2d}.
 * A bare number counts as seconds.
 */
public final class Durations {

    private Durations() {
    }

    public static Duration parse(String input, Duration fallback) {
        if (input == null) {
            return fallback;
        }
        String value = input.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        if (value.isEmpty()) {
            return fallback;
        }
        if (value.equals("0") || value.equals("none") || value.equals("off")) {
            return Duration.ZERO;
        }
        long totalMillis = 0L;
        StringBuilder number = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isDigit(c) || c == '.') {
                number.append(c);
                continue;
            }
            if (number.isEmpty()) {
                return fallback;
            }
            double amount;
            try {
                amount = Double.parseDouble(number.toString());
            } catch (NumberFormatException failure) {
                return fallback;
            }
            long unitMillis;
            if (c == 't') {
                unitMillis = 50L;
            } else if (c == 's') {
                unitMillis = 1000L;
            } else if (c == 'm') {
                if (i + 1 < value.length() && value.charAt(i + 1) == 's') {
                    unitMillis = 1L;
                    i++;
                } else {
                    unitMillis = 60_000L;
                }
            } else if (c == 'h') {
                unitMillis = 3_600_000L;
            } else if (c == 'd') {
                unitMillis = 86_400_000L;
            } else if (c == 'w') {
                unitMillis = 604_800_000L;
            } else {
                return fallback;
            }
            totalMillis += Math.round(amount * unitMillis);
            number.setLength(0);
            any = true;
        }
        if (!number.isEmpty()) {
            try {
                totalMillis += Math.round(Double.parseDouble(number.toString()) * 1000L);
                any = true;
            } catch (NumberFormatException failure) {
                return fallback;
            }
        }
        return any ? Duration.ofMillis(Math.max(0L, totalMillis)) : fallback;
    }

    public static long ticks(Duration duration) {
        if (duration == null) {
            return 0L;
        }
        return Math.max(0L, duration.toMillis() / 50L);
    }

    /**
     * Formats as {@code 1h 5m}, {@code 3m 20s} or {@code 12s}, keeping the two largest units.
     */
    public static String format(Duration duration) {
        if (duration == null || duration.isNegative() || duration.isZero()) {
            return "0s";
        }
        long seconds = (duration.toMillis() + 999L) / 1000L;
        long days = seconds / 86_400L;
        long hours = (seconds % 86_400L) / 3_600L;
        long minutes = (seconds % 3_600L) / 60L;
        long secs = seconds % 60L;
        if (days > 0) {
            return hours > 0 ? days + "d " + hours + "h" : days + "d";
        }
        if (hours > 0) {
            return minutes > 0 ? hours + "h " + minutes + "m" : hours + "h";
        }
        if (minutes > 0) {
            return secs > 0 ? minutes + "m " + secs + "s" : minutes + "m";
        }
        return secs + "s";
    }
}
