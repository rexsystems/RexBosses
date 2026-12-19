package me.rexsystems.rexBosses.boss;

import me.rexsystems.rexBosses.ability.AbilitySpec;
import me.rexsystems.rexBosses.reward.RewardTable;
import me.rexsystems.rexBosses.schedule.SpawnSchedule;
import me.rexsystems.rexBosses.util.Effects;
import me.rexsystems.rexBosses.util.ItemSpec;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.entity.EntityType;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Everything read from one file in {@code plugins/RexBosses/bosses/}.
 */
public record BossDefinition(
        String id,
        String displayName,
        EntityType type,
        double health,
        Stats stats,
        EquipmentSet equipment,
        List<EffectSpec> effects,
        Set<String> immunities,
        Bar bar,
        List<PhaseSpec> phases,
        List<AbilitySpec> abilities,
        long abilityIntervalTicks,
        Aggro aggro,
        Spawn spawn,
        Egg egg,
        Schedule schedule,
        RewardTable rewards,
        Drops drops,
        ItemSpec icon,
        List<String> description) {

    public record Stats(Double attackDamage, double damageMultiplier, Double armor, Double armorToughness,
                        Double speed, Double knockbackResistance, Double followRange, Double scale, boolean baby,
                        boolean glowing, boolean silent, boolean nameVisible, double maxDamagePerHit) {
    }

    public record Bar(boolean enabled, String text, BossBar.Color color, BossBar.Overlay overlay, double range) {
    }

    public enum AggroMode {
        NEAREST, TOP_DAMAGE, RANDOM, VANILLA
    }

    public record Aggro(AggroMode mode, long retargetTicks) {
    }

    public enum EmptyAction {
        NOTHING, HEAL, DESPAWN
    }

    public record Spawn(String arena, int maxAlive, double leashRadius, boolean leashHeal, long emptyTimeoutTicks,
                        EmptyAction emptyAction, long despawnAfterTicks, long spawnShieldTicks, boolean announce,
                        List<String> spawnMessage, List<String> deathMessage, Effects.SoundSpec spawnSound,
                        Effects.SoundSpec deathSound, boolean lightningOnSpawn, List<String> spawnCommands,
                        List<String> deathCommands) {
    }

    public record Egg(boolean enabled, ItemSpec item, boolean arenaOnly, long cooldownTicks, List<String> worlds) {
    }

    public record Schedule(boolean enabled, SpawnSchedule schedule, String arena, int minPlayers, List<Integer> warnings,
                           boolean skipIfAlive) {
    }

    public record Drops(boolean vanilla, int xp, boolean minionDrops) {
    }

    /**
     * Health thresholds of the phases in order, for {@link HealthMath#phaseFor}.
     */
    public double[] thresholds() {
        double[] values = new double[phases.size()];
        for (int i = 0; i < phases.size(); i++) {
            values[i] = phases.get(i).threshold();
        }
        return values;
    }

    public PhaseSpec phase(int number) {
        if (number <= 0 || number > phases.size()) {
            return null;
        }
        return phases.get(number - 1);
    }

    public static BossBar.Color barColor(String raw, BossBar.Color fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return BossBar.Color.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException failure) {
            return fallback;
        }
    }

    public static BossBar.Overlay barOverlay(String raw, BossBar.Overlay fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String value = raw.trim().toUpperCase(Locale.ROOT).replace("SEGMENTED", "NOTCHED").replace("SOLID", "PROGRESS");
        try {
            return BossBar.Overlay.valueOf(value);
        } catch (IllegalArgumentException failure) {
            return fallback;
        }
    }
}
