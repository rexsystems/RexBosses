package me.rexsystems.rexBosses.boss;

/**
 * Bosses keep their own health pool, so they can have far more health than the 1024 the game allows. The entity's
 * real health bar only mirrors that pool. These helpers hold the arithmetic so it can be tested on its own.
 */
public final class HealthMath {

    /**
     * Highest real max health a boss entity gets. Pools up to this size match the real health one to one.
     */
    public static final double ENTITY_HEALTH_CAP = 1000D;

    private HealthMath() {
    }

    public static double entityMaxFor(double poolMax) {
        return Math.max(1D, Math.min(ENTITY_HEALTH_CAP, poolMax));
    }

    /**
     * Real health the entity should show for a pool value. Stays above zero while the pool is alive, so rounding
     * can never kill the entity early.
     */
    public static double entityHealthFor(double pool, double poolMax, double entityMax) {
        if (pool <= 0D || poolMax <= 0D) {
            return 0D;
        }
        double scaled = entityMax * (pool / poolMax);
        return Math.max(0.5D, Math.min(entityMax, scaled));
    }

    public static double percent(double pool, double poolMax) {
        if (poolMax <= 0D) {
            return 0D;
        }
        return Math.max(0D, Math.min(100D, pool * 100D / poolMax));
    }

    /**
     * Reads a heal amount: {@code 50} is fifty health, {@code 10%} is a tenth of the max pool.
     */
    public static double amount(String raw, double poolMax) {
        if (raw == null || raw.isBlank()) {
            return 0D;
        }
        String text = raw.trim();
        try {
            if (text.endsWith("%")) {
                double percent = Double.parseDouble(text.substring(0, text.length() - 1).trim());
                return Math.max(0D, poolMax * percent / 100D);
            }
            return Math.max(0D, Double.parseDouble(text));
        } catch (NumberFormatException failure) {
            return 0D;
        }
    }

    /**
     * Phase number for a health percent. Thresholds come from the phases in order (for example 70 then 35); the
     * result is how many of them the percent has reached, so 0 is the opening phase.
     */
    public static int phaseFor(double percent, double[] thresholds) {
        int phase = 0;
        if (thresholds == null) {
            return 0;
        }
        for (int i = 0; i < thresholds.length; i++) {
            if (percent <= thresholds[i]) {
                phase = i + 1;
            }
        }
        return phase;
    }
}
