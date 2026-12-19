package me.rexsystems.rexBosses.boss;

import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.Registries;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

import java.time.Duration;
import java.util.List;

/**
 * Helpers a boss calls in. They die with the boss, never drop loot unless told to, and don't count for rewards.
 */
public record MinionSpec(EntityType type, String name, double health, Double damage, Double speed, boolean baby,
                         List<EffectSpec> effects, EquipmentSet equipment, int lifetimeTicks, boolean drops) {

    public static MinionSpec read(ConfigurationSection section, List<String> problems, String where) {
        if (section == null) {
            return null;
        }
        String typeName = section.getString("type", "ZOMBIE");
        EntityType type = Registries.entityType(typeName);
        if (type == null || type.getEntityClass() == null || !org.bukkit.entity.Mob.class.isAssignableFrom(type.getEntityClass())
                || !type.isSpawnable()) {
            problems.add(where + ": unknown or unusable minion type '" + typeName + "'");
            return null;
        }
        Duration lifetime = Durations.parse(section.getString("lifetime", "0"), Duration.ZERO);
        return new MinionSpec(type,
                section.getString("name", ""),
                Math.max(1D, section.getDouble("health", 20D)),
                section.isSet("damage") ? section.getDouble("damage") : null,
                section.isSet("speed") ? section.getDouble("speed") : null,
                section.getBoolean("baby", false),
                EffectSpec.parseAll(section.getStringList("effects"), -1, problems, where),
                EquipmentSet.read(section.getConfigurationSection("equipment"), problems, where + ".equipment"),
                (int) Durations.ticks(lifetime),
                section.getBoolean("drops", false));
    }
}
