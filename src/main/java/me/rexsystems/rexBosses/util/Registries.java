package me.rexsystems.rexBosses.util;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;
import java.util.Map;

/**
 * Looks things up by name in a way that survives the renames between 1.21 and 26.x. Every lookup returns null
 * instead of throwing, so one typo in a boss file never breaks the whole boss.
 */
public final class Registries {

    private static final Map<String, String> PARTICLE_ALIASES = Map.ofEntries(
            Map.entry("REDSTONE", "DUST"),
            Map.entry("EXPLOSION_HUGE", "EXPLOSION_EMITTER"),
            Map.entry("EXPLOSION_LARGE", "EXPLOSION"),
            Map.entry("EXPLOSION_NORMAL", "POOF"),
            Map.entry("SPELL_WITCH", "WITCH"),
            Map.entry("SPELL_MOB", "ENTITY_EFFECT"),
            Map.entry("SMOKE_NORMAL", "SMOKE"),
            Map.entry("SMOKE_LARGE", "LARGE_SMOKE"),
            Map.entry("DRIP_LAVA", "DRIPPING_LAVA"),
            Map.entry("SNOW_SHOVEL", "ITEM_SNOWBALL"),
            Map.entry("VILLAGER_ANGRY", "ANGRY_VILLAGER"),
            Map.entry("FIREWORKS_SPARK", "FIREWORK"),
            Map.entry("CRIT_MAGIC", "ENCHANTED_HIT"),
            Map.entry("TOTEM", "TOTEM_OF_UNDYING"),
            Map.entry("WATER_SPLASH", "SPLASH"));

    private static final Map<String, String> EFFECT_ALIASES = Map.ofEntries(
            Map.entry("slow", "slowness"),
            Map.entry("fast_digging", "haste"),
            Map.entry("slow_digging", "mining_fatigue"),
            Map.entry("increase_damage", "strength"),
            Map.entry("heal", "instant_health"),
            Map.entry("harm", "instant_damage"),
            Map.entry("jump", "jump_boost"),
            Map.entry("confusion", "nausea"),
            Map.entry("damage_resistance", "resistance"));

    private Registries() {
    }

    private static NamespacedKey key(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String value = input.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        try {
            NamespacedKey parsed = NamespacedKey.fromString(value);
            return parsed;
        } catch (IllegalArgumentException failure) {
            return null;
        }
    }

    /**
     * Tries every name in order, for example {@code "max_health", "generic.max_health"}.
     */
    public static Attribute attribute(String... names) {
        for (String name : names) {
            NamespacedKey key = key(name);
            if (key == null) {
                continue;
            }
            try {
                Attribute attribute = Registry.ATTRIBUTE.get(key);
                if (attribute != null) {
                    return attribute;
                }
            } catch (Throwable ignored) {
                // Try the next name.
            }
        }
        return null;
    }

    public static Attribute maxHealth() {
        return attribute("max_health", "generic.max_health");
    }

    public static Attribute attackDamage() {
        return attribute("attack_damage", "generic.attack_damage");
    }

    public static Attribute armor() {
        return attribute("armor", "generic.armor");
    }

    public static Attribute armorToughness() {
        return attribute("armor_toughness", "generic.armor_toughness");
    }

    public static Attribute movementSpeed() {
        return attribute("movement_speed", "generic.movement_speed");
    }

    public static Attribute knockbackResistance() {
        return attribute("knockback_resistance", "generic.knockback_resistance");
    }

    public static Attribute followRange() {
        return attribute("follow_range", "generic.follow_range");
    }

    public static Attribute scale() {
        return attribute("scale", "generic.scale");
    }

    public static Attribute attackKnockback() {
        return attribute("attack_knockback", "generic.attack_knockback");
    }

    public static PotionEffectType effect(String name) {
        if (name == null) {
            return null;
        }
        String lower = name.trim().toLowerCase(Locale.ROOT);
        lower = EFFECT_ALIASES.getOrDefault(lower, lower);
        NamespacedKey key = key(lower);
        if (key == null) {
            return null;
        }
        try {
            return Registry.EFFECT.get(key);
        } catch (Throwable failure) {
            return null;
        }
    }

    public static Enchantment enchantment(String name) {
        if (name == null) {
            return null;
        }
        String lower = name.trim().toLowerCase(Locale.ROOT);
        lower = switch (lower) {
            case "damage_all" -> "sharpness";
            case "arrow_damage" -> "power";
            case "protection_environmental" -> "protection";
            case "durability" -> "unbreaking";
            case "loot_bonus_mobs" -> "looting";
            case "loot_bonus_blocks" -> "fortune";
            case "dig_speed" -> "efficiency";
            case "arrow_fire" -> "flame";
            case "arrow_knockback" -> "punch";
            default -> lower;
        };
        NamespacedKey key = key(lower);
        if (key == null) {
            return null;
        }
        try {
            return Registry.ENCHANTMENT.get(key);
        } catch (Throwable failure) {
            return null;
        }
    }

    public static Particle particle(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String upper = name.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", "");
        upper = PARTICLE_ALIASES.getOrDefault(upper, upper);
        try {
            return Particle.valueOf(upper);
        } catch (Throwable failure) {
            return null;
        }
    }

    public static String particleName(String name) {
        if (name == null) {
            return "";
        }
        String upper = name.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", "");
        return PARTICLE_ALIASES.getOrDefault(upper, upper);
    }

    public static EntityType entityType(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String upper = name.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", "");
        if (upper.equals("MUSHROOM_COW")) {
            upper = "MOOSHROOM";
        } else if (upper.equals("SNOWMAN")) {
            upper = "SNOW_GOLEM";
        } else if (upper.equals("PIG_ZOMBIE")) {
            upper = "ZOMBIFIED_PIGLIN";
        }
        try {
            return EntityType.valueOf(upper);
        } catch (Throwable failure) {
            return null;
        }
    }

    public static Material material(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        try {
            return Material.matchMaterial(name.trim());
        } catch (Throwable failure) {
            return null;
        }
    }
}
