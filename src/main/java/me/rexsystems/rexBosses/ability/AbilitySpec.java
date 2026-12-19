package me.rexsystems.rexBosses.ability;

import me.rexsystems.rexBosses.boss.EffectSpec;
import me.rexsystems.rexBosses.boss.MinionSpec;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.Effects;
import org.bukkit.configuration.ConfigurationSection;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * One ability from a boss file. Every number has a sensible default for its type, so a two line ability works.
 */
public record AbilitySpec(
        String id,
        AbilityType type,
        long cooldownTicks,
        double chance,
        Set<Integer> phases,
        double minHealth,
        double maxHealth,
        double range,
        TargetMode target,
        int maxTargets,
        double damage,
        double radius,
        double knockback,
        double vertical,
        int warningTicks,
        int count,
        double speed,
        double spread,
        float power,
        int fireTicks,
        int durationTicks,
        List<EffectSpec> effects,
        String heal,
        String projectile,
        String teleportMode,
        MinionSpec minion,
        int maxMinions,
        List<String> commands,
        String message,
        String title,
        String subtitle,
        Effects.SoundSpec sound,
        Effects.ParticleSpec particle,
        Effects.ParticleSpec warningParticle) {

    public static AbilitySpec read(String id, ConfigurationSection section, List<String> problems, String where) {
        AbilityType type = AbilityType.parse(section.getString("type", id));
        if (type == null) {
            problems.add(where + ": unknown ability type '" + section.getString("type", id) + "'");
            return null;
        }
        Duration cooldown = Durations.parse(section.getString("cooldown", defaultCooldown(type)), Duration.ofSeconds(10));
        Set<Integer> phases = new HashSet<>();
        if (section.isList("phases")) {
            for (Object value : section.getList("phases", List.of())) {
                if (value instanceof Number number) {
                    phases.add(number.intValue());
                } else if (value != null) {
                    try {
                        phases.add(Integer.parseInt(value.toString().trim()));
                    } catch (NumberFormatException failure) {
                        problems.add(where + ": bad phase number '" + value + "'");
                    }
                }
            }
        } else if (section.isInt("phases")) {
            phases.add(section.getInt("phases"));
        }

        MinionSpec minion = null;
        if (type == AbilityType.SUMMON) {
            minion = MinionSpec.read(section.getConfigurationSection("minion"), problems, where + ".minion");
            if (minion == null) {
                problems.add(where + ": SUMMON needs a minion section");
                return null;
            }
        }
        String warningName = section.getString("warning-particle", defaultWarningParticle(type));
        Effects.ParticleSpec warning = Effects.ParticleSpec.parse(warningName,
                section.getString("warning-color", "#ff3030"), 1.4F, 1, 0, 0);

        return new AbilitySpec(
                id.toLowerCase(Locale.ROOT),
                type,
                Math.max(1L, Durations.ticks(cooldown)),
                Math.max(0D, Math.min(100D, section.getDouble("chance", 100D))),
                Set.copyOf(phases),
                section.getDouble("min-health", 0D),
                section.getDouble("max-health", 100D),
                Math.max(1D, section.getDouble("range", defaultRange(type))),
                TargetMode.parse(section.getString("target"), defaultTarget(type)),
                Math.max(1, section.getInt("max-targets", type == AbilityType.LIGHTNING || type == AbilityType.METEOR ? 3 : 10)),
                Math.max(0D, section.getDouble("damage", defaultDamage(type))),
                Math.max(0.5D, section.getDouble("radius", defaultRadius(type))),
                section.getDouble("knockback", type == AbilityType.SHOCKWAVE ? 1.2D : type == AbilityType.PULL ? 1.0D : 0D),
                section.getDouble("vertical", type == AbilityType.THROW ? 1.2D : 0.4D),
                (int) Durations.ticks(Durations.parse(section.getString("warning", defaultWarning(type)), Duration.ZERO)),
                Math.max(1, section.getInt("count", type == AbilityType.METEOR ? 5 : type == AbilityType.SUMMON ? 3 : 1)),
                section.getDouble("speed", 1.6D),
                Math.max(0D, section.getDouble("spread", 0.1D)),
                (float) Math.max(0D, section.getDouble("power", type == AbilityType.EXPLOSION ? 3D : 1.5D)),
                (int) Durations.ticks(Durations.parse(section.getString("fire", type == AbilityType.FIRE ? "5s" : "0"), Duration.ZERO)),
                (int) Durations.ticks(Durations.parse(section.getString("duration", defaultDuration(type)), Duration.ofSeconds(5))),
                EffectSpec.parseAll(section.getStringList("effects"), 5, problems, where),
                section.getString("amount", "10%"),
                section.getString("projectile", "FIREBALL"),
                section.getString("mode", "BEHIND"),
                minion,
                Math.max(1, section.getInt("max-alive", 8)),
                List.copyOf(section.getStringList("commands")),
                section.getString("message", ""),
                section.getString("title", ""),
                section.getString("subtitle", ""),
                Effects.SoundSpec.parse(section.getString("sound", defaultSound(type)), 1.5F, 1F),
                Effects.ParticleSpec.read(section, "particle", defaultParticle(type)),
                warning);
    }

    public boolean activeIn(int phase) {
        return phases.isEmpty() || phases.contains(phase);
    }

    private static String defaultCooldown(AbilityType type) {
        return switch (type) {
            case SUMMON, HEAL, SHIELD -> "30s";
            case BUFF, METEOR, LASER -> "20s";
            case TELEPORT, PROJECTILE -> "8s";
            default -> "12s";
        };
    }

    private static double defaultRange(AbilityType type) {
        return switch (type) {
            case SHOCKWAVE, EXPLOSION -> 8D;
            case PULL -> 16D;
            case LASER, PROJECTILE, TELEPORT, LEAP -> 24D;
            default -> 18D;
        };
    }

    private static TargetMode defaultTarget(AbilityType type) {
        return switch (type) {
            case LIGHTNING, METEOR -> TargetMode.RANDOM;
            case PROJECTILE, LASER, LEAP, TELEPORT -> TargetMode.TARGET;
            default -> TargetMode.ALL;
        };
    }

    private static double defaultDamage(AbilityType type) {
        return switch (type) {
            case LIGHTNING, LASER -> 8D;
            case SHOCKWAVE, LEAP -> 6D;
            case METEOR -> 7D;
            case PROJECTILE -> 6D;
            case PULL, THROW -> 2D;
            default -> 0D;
        };
    }

    private static double defaultRadius(AbilityType type) {
        return switch (type) {
            case SHOCKWAVE -> 6D;
            case METEOR, LEAP -> 3D;
            case LIGHTNING -> 2D;
            case LASER -> 1.2D;
            case SUMMON -> 4D;
            default -> 3D;
        };
    }

    private static String defaultWarning(AbilityType type) {
        return switch (type) {
            case LIGHTNING, METEOR -> "1.5s";
            case LASER -> "1.25s";
            case SHOCKWAVE -> "1s";
            default -> "0";
        };
    }

    private static String defaultDuration(AbilityType type) {
        return switch (type) {
            case SHIELD -> "4s";
            case FREEZE -> "3s";
            case BUFF -> "10s";
            default -> "5s";
        };
    }

    private static String defaultSound(AbilityType type) {
        return switch (type) {
            case LIGHTNING -> "entity.lightning_bolt.thunder";
            case PROJECTILE -> "entity.blaze.shoot";
            case SHOCKWAVE -> "entity.generic.explode";
            case METEOR -> "entity.generic.explode";
            case LASER -> "entity.guardian.attack";
            case PULL -> "entity.evoker.prepare_attack";
            case THROW -> "entity.ravager.roar";
            case LEAP -> "entity.ravager.attack";
            case TELEPORT -> "entity.enderman.teleport";
            case SUMMON -> "entity.evoker.prepare_summon";
            case POTION -> "entity.witch.throw";
            case BUFF -> "entity.wither.ambient";
            case HEAL -> "entity.illusioner.cast_spell";
            case SHIELD -> "block.beacon.activate";
            case FREEZE -> "block.glass.break";
            case FIRE -> "item.firecharge.use";
            case EXPLOSION -> "entity.generic.explode";
            case COMMAND -> "none";
        };
    }

    private static String defaultParticle(AbilityType type) {
        return switch (type) {
            case LIGHTNING -> "ELECTRIC_SPARK";
            case SHOCKWAVE -> "CLOUD";
            case METEOR -> "LAVA";
            case LASER -> "END_ROD";
            case PULL -> "PORTAL";
            case THROW -> "CLOUD";
            case LEAP -> "LARGE_SMOKE";
            case TELEPORT -> "PORTAL";
            case SUMMON -> "SOUL";
            case POTION -> "WITCH";
            case BUFF -> "ANGRY_VILLAGER";
            case HEAL -> "HEART";
            case SHIELD -> "ENCHANT";
            case FREEZE -> "SNOWFLAKE";
            case FIRE -> "FLAME";
            case EXPLOSION -> "EXPLOSION_EMITTER";
            default -> "none";
        };
    }

    private static String defaultWarningParticle(AbilityType type) {
        return switch (type) {
            case LIGHTNING, METEOR, SHOCKWAVE, LASER, LEAP -> "DUST";
            default -> "none";
        };
    }
}
