package me.rexsystems.rexBosses.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Numbers {

    private static final ThreadLocal<DecimalFormat> WHOLE = ThreadLocal.withInitial(
            () -> new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US)));
    private static final ThreadLocal<DecimalFormat> ONE_DECIMAL = ThreadLocal.withInitial(
            () -> new DecimalFormat("#,##0.#", DecimalFormatSymbols.getInstance(Locale.US)));

    private Numbers() {
    }

    public static String whole(double value) {
        return WHOLE.get().format(Math.round(value));
    }

    public static String decimal(double value) {
        return ONE_DECIMAL.get().format(value);
    }

    /**
     * Short form for big numbers: 950, 12.5K, 3.2M.
     */
    public static String compact(double value) {
        double abs = Math.abs(value);
        if (abs >= 1_000_000_000D) {
            return decimal(value / 1_000_000_000D) + "B";
        }
        if (abs >= 1_000_000D) {
            return decimal(value / 1_000_000D) + "M";
        }
        if (abs >= 10_000D) {
            return decimal(value / 1_000D) + "K";
        }
        return whole(value);
    }

    public static double parseDouble(String input, double fallback) {
        if (input == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(input.trim());
        } catch (NumberFormatException failure) {
            return fallback;
        }
    }

    public static int parseInt(String input, int fallback) {
        if (input == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(input.trim());
        } catch (NumberFormatException failure) {
            return fallback;
        }
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
