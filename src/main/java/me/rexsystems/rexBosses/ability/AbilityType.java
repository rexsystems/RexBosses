package me.rexsystems.rexBosses.ability;

import java.util.Locale;

public enum AbilityType {
    /** Lightning on the targets after a warning circle. */
    LIGHTNING,
    /** Fireballs, arrows, skulls or snowballs at the targets. */
    PROJECTILE,
    /** Ground slam around the boss: damage and knockback. */
    SHOCKWAVE,
    /** Burning rocks fall where the warning circles were. */
    METEOR,
    /** A beam locks onto a spot and fires after the warning; step out of the line to dodge. */
    LASER,
    /** Drags nearby players to the boss. */
    PULL,
    /** Throws targets into the air. */
    THROW,
    /** The boss jumps at a target and slams down where it lands. */
    LEAP,
    /** The boss teleports behind, to, or near a target. */
    TELEPORT,
    /** Calls in minions. */
    SUMMON,
    /** Potion effects on the targets. */
    POTION,
    /** Potion effects on the boss itself. */
    BUFF,
    /** Heals the boss. */
    HEAL,
    /** The boss can't be hurt for a while. */
    SHIELD,
    /** Freezes the targets in place. */
    FREEZE,
    /** Sets the targets on fire. */
    FIRE,
    /** An explosion at the boss that breaks no blocks. */
    EXPLOSION,
    /** Console commands for each target. */
    COMMAND;

    public static AbilityType parse(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (value) {
            case "FIREBALL", "ARROWS", "ARROW", "SHOOT", "VOLLEY" -> PROJECTILE;
            case "SLAM", "GROUND_SLAM", "AOE" -> SHOCKWAVE;
            case "METEORS", "METEOR_SHOWER" -> METEOR;
            case "BEAM" -> LASER;
            case "YANK" -> PULL;
            case "LAUNCH", "KNOCKUP" -> THROW;
            case "JUMP" -> LEAP;
            case "BLINK" -> TELEPORT;
            case "MINIONS", "SPAWN" -> SUMMON;
            case "EFFECT", "DEBUFF" -> POTION;
            case "SELF_BUFF", "ENRAGE" -> BUFF;
            case "INVULNERABLE", "IMMUNE" -> SHIELD;
            case "ICE", "FROST" -> FREEZE;
            case "BURN", "IGNITE" -> FIRE;
            case "EXPLODE", "BOOM" -> EXPLOSION;
            case "COMMANDS" -> COMMAND;
            default -> {
                try {
                    yield AbilityType.valueOf(value);
                } catch (IllegalArgumentException failure) {
                    yield null;
                }
            }
        };
    }
}
