package me.rexsystems.rexBosses.boss;

import me.rexsystems.rexBosses.util.Numbers;
import me.rexsystems.rexBosses.util.Registries;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * A potion effect written as {@code TYPE:LEVEL:SECONDS}, for example {@code slowness:2:5}. Level starts at 1.
 * Seconds can be left out for effects that last as long as the boss lives.
 */
public record EffectSpec(PotionEffectType type, int amplifier, int durationTicks) {

    public static EffectSpec parse(String raw, int defaultSeconds) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String[] parts = raw.trim().split("\\s*[:;\\s]\\s*");
        PotionEffectType type = Registries.effect(parts[0]);
        if (type == null) {
            return null;
        }
        int level = parts.length > 1 ? Math.max(1, Numbers.parseInt(parts[1], 1)) : 1;
        double seconds = parts.length > 2 ? Numbers.parseDouble(parts[2], defaultSeconds) : defaultSeconds;
        int ticks = seconds < 0 ? PotionEffect.INFINITE_DURATION : (int) Math.max(1, Math.round(seconds * 20));
        return new EffectSpec(type, level - 1, ticks);
    }

    public static List<EffectSpec> parseAll(Collection<String> raw, int defaultSeconds, List<String> problems, String where) {
        List<EffectSpec> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String entry : raw) {
            EffectSpec spec = parse(entry, defaultSeconds);
            if (spec == null) {
                if (problems != null) {
                    problems.add(where + ": unknown effect '" + entry + "'");
                }
            } else {
                result.add(spec);
            }
        }
        return result;
    }

    public PotionEffect create() {
        return new PotionEffect(type, durationTicks, amplifier, false, true, true);
    }

    public PotionEffect create(boolean particles) {
        return new PotionEffect(type, durationTicks, amplifier, false, particles, true);
    }
}
