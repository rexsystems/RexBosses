package me.rexsystems.rexBosses.boss;

import me.rexsystems.rexBosses.ability.AbilitySpec;
import me.rexsystems.rexBosses.reward.RewardTable;
import me.rexsystems.rexBosses.schedule.SpawnSchedule;
import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.Effects;
import me.rexsystems.rexBosses.util.ItemSpec;
import me.rexsystems.rexBosses.util.Registries;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;

import java.io.File;
import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Reads every {@code .yml} in the bosses folder. A broken boss is skipped with a clear list of what is wrong;
 * the other bosses still load.
 */
public final class BossLoader {

    private final Logger logger;
    private final double defaultMinPercent;
    private final ZoneId zone;

    public BossLoader(Logger logger, double defaultMinPercent, ZoneId zone) {
        this.logger = logger;
        this.defaultMinPercent = defaultMinPercent;
        this.zone = zone;
    }

    public Map<String, BossDefinition> loadAll(File folder) {
        Map<String, BossDefinition> result = new LinkedHashMap<>();
        File[] files = folder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) {
            return result;
        }
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File file : files) {
            String id = file.getName().substring(0, file.getName().length() - 4).toLowerCase(Locale.ROOT).replace(' ', '_');
            if (!id.matches("[a-z0-9_\\-]+")) {
                logger.warning("Skipped bosses/" + file.getName() + ": use only letters, numbers, - and _ in boss file names.");
                continue;
            }
            YamlConfiguration yaml = new YamlConfiguration();
            try {
                yaml.load(file);
            } catch (Exception failure) {
                logger.warning("Skipped bosses/" + file.getName() + ": the YAML is broken (" + failure.getMessage() + ")");
                continue;
            }
            if (!yaml.getBoolean("enabled", true)) {
                continue;
            }
            List<String> problems = new ArrayList<>();
            BossDefinition definition = read(id, yaml, problems);
            for (String problem : problems) {
                logger.warning("bosses/" + file.getName() + ": " + problem);
            }
            if (definition != null) {
                result.put(id, definition);
            }
        }
        return result;
    }

    public BossDefinition read(String id, ConfigurationSection yaml, List<String> problems) {
        String typeName = yaml.getString("type", "ZOMBIE");
        EntityType type = Registries.entityType(typeName);
        if (type == null || type.getEntityClass() == null || !Mob.class.isAssignableFrom(type.getEntityClass())
                || !type.isSpawnable()) {
            problems.add("type '" + typeName + "' is not a mob that can be spawned; boss not loaded");
            return null;
        }
        double health = yaml.getDouble("health", 500D);
        if (health <= 0) {
            problems.add("health must be above 0; using 500");
            health = 500D;
        }

        ConfigurationSection attributes = yaml.getConfigurationSection("attributes");
        BossDefinition.Stats stats = new BossDefinition.Stats(
                optional(attributes, "damage"),
                attributes == null ? 1D : Math.max(0D, attributes.getDouble("damage-multiplier", 1D)),
                optional(attributes, "armor"),
                optional(attributes, "armor-toughness"),
                optional(attributes, "speed"),
                optional(attributes, "knockback-resistance"),
                optional(attributes, "follow-range"),
                optional(attributes, "scale"),
                yaml.getBoolean("baby", false),
                yaml.getBoolean("glowing", false),
                yaml.getBoolean("silent", false),
                yaml.getBoolean("name-visible", true),
                attributes == null ? 0D : Math.max(0D, attributes.getDouble("max-damage-per-hit", 0D)));

        Set<String> immunities = new HashSet<>();
        for (String cause : yaml.getStringList("immune-to")) {
            immunities.add(cause.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        }

        ConfigurationSection barSection = yaml.getConfigurationSection("boss-bar");
        BossDefinition.Bar bar = new BossDefinition.Bar(
                barSection == null || barSection.getBoolean("enabled", true),
                barSection == null ? "{name} <gray>| <white>{health}</white><gray>/</gray>{max_health} <red>❤"
                        : barSection.getString("text", "{name} <gray>| <white>{health}</white><gray>/</gray>{max_health} <red>❤"),
                BossDefinition.barColor(barSection == null ? null : barSection.getString("color"), BossBar.Color.RED),
                BossDefinition.barOverlay(barSection == null ? null : barSection.getString("style"), BossBar.Overlay.NOTCHED_10),
                barSection == null ? 48D : Math.max(8D, barSection.getDouble("range", 48D)));

        List<PhaseSpec> phases = new ArrayList<>();
        ConfigurationSection phaseSection = yaml.getConfigurationSection("phases");
        if (phaseSection != null) {
            List<ConfigurationSection> sections = new ArrayList<>();
            for (String key : phaseSection.getKeys(false)) {
                ConfigurationSection section = phaseSection.getConfigurationSection(key);
                if (section != null) {
                    sections.add(section);
                }
            }
            sections.sort(Comparator.comparingDouble((ConfigurationSection s) -> s.getDouble("health-below", s.getDouble("health", 0))).reversed());
            int number = 1;
            for (ConfigurationSection section : sections) {
                PhaseSpec phase = PhaseSpec.read(number, section, problems, "phases." + section.getName());
                if (phase != null) {
                    phases.add(phase);
                    number++;
                }
            }
        }

        List<AbilitySpec> abilities = new ArrayList<>();
        ConfigurationSection abilitySection = yaml.getConfigurationSection("abilities");
        if (abilitySection != null) {
            for (String key : abilitySection.getKeys(false)) {
                ConfigurationSection section = abilitySection.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                AbilitySpec ability = AbilitySpec.read(key, section, problems, "abilities." + key);
                if (ability != null) {
                    abilities.add(ability);
                }
            }
        }

        ConfigurationSection aggroSection = yaml.getConfigurationSection("aggro");
        BossDefinition.AggroMode aggroMode = BossDefinition.AggroMode.NEAREST;
        if (aggroSection != null) {
            try {
                aggroMode = BossDefinition.AggroMode.valueOf(aggroSection.getString("mode", "NEAREST").toUpperCase(Locale.ROOT).replace('-', '_'));
            } catch (IllegalArgumentException failure) {
                problems.add("aggro.mode must be NEAREST, TOP_DAMAGE, RANDOM or VANILLA");
            }
        }
        BossDefinition.Aggro aggro = new BossDefinition.Aggro(aggroMode,
                Math.max(20L, Durations.ticks(Durations.parse(aggroSection == null ? "8s" : aggroSection.getString("retarget", "8s"), Duration.ofSeconds(8)))));

        ConfigurationSection spawnSection = section(yaml, "spawn");
        BossDefinition.EmptyAction emptyAction = BossDefinition.EmptyAction.HEAL;
        try {
            emptyAction = BossDefinition.EmptyAction.valueOf(spawnSection.getString("empty-action", "HEAL").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException failure) {
            problems.add("spawn.empty-action must be NOTHING, HEAL or DESPAWN");
        }
        BossDefinition.Spawn spawn = new BossDefinition.Spawn(
                blankToNull(spawnSection.getString("arena", "")),
                Math.max(1, spawnSection.getInt("max-alive", 1)),
                Math.max(0D, spawnSection.getDouble("leash-radius", 40D)),
                spawnSection.getBoolean("leash-heal", false),
                ticks(spawnSection.getString("empty-timeout", "2m")),
                emptyAction,
                ticks(spawnSection.getString("despawn-after", "0")),
                ticks(spawnSection.getString("spawn-shield", "2s")),
                spawnSection.getBoolean("announce", true),
                lines(spawnSection, "spawn-message"),
                lines(spawnSection, "death-message"),
                Effects.SoundSpec.parse(spawnSection.getString("spawn-sound", "entity.wither.spawn"), 3F, 1F),
                Effects.SoundSpec.parse(spawnSection.getString("death-sound", "ui.toast.challenge_complete"), 1F, 1F),
                spawnSection.getBoolean("lightning", true),
                List.copyOf(spawnSection.getStringList("commands")),
                List.copyOf(spawnSection.getStringList("death-commands")));

        ConfigurationSection eggSection = section(yaml, "egg");
        ItemSpec eggItem = ItemSpec.read(eggSection.getConfigurationSection("item"), problems, "egg.item");
        if (eggItem == null) {
            eggItem = ItemSpec.simple(Material.matchMaterial(defaultEgg(type)) == null ? Material.GHAST_SPAWN_EGG
                            : Material.matchMaterial(defaultEgg(type)),
                    "<gradient:#ff8a00:#ff3d00><bold>{name} Egg</bold></gradient>",
                    List.of("<gray>Right click a block to summon", "<gray>the boss <white>{name}<gray>.", "",
                            "<dark_gray>RexBosses"));
        }
        BossDefinition.Egg egg = new BossDefinition.Egg(
                eggSection.getBoolean("enabled", true), eggItem,
                eggSection.getBoolean("arena-only", false),
                ticks(eggSection.getString("cooldown", "0")),
                List.copyOf(eggSection.getStringList("worlds")));

        ConfigurationSection scheduleSection = section(yaml, "schedule");
        List<String> scheduleProblems = new ArrayList<>();
        SpawnSchedule schedule = new SpawnSchedule(
                SpawnSchedule.parseTimes(scheduleSection.getStringList("times"), scheduleProblems),
                SpawnSchedule.parseDays(scheduleSection.getStringList("days"), scheduleProblems),
                Durations.parse(scheduleSection.getString("every", "0"), Duration.ZERO),
                zone);
        for (String problem : scheduleProblems) {
            problems.add("schedule: " + problem);
        }
        List<Integer> warnings = new ArrayList<>();
        for (String warning : scheduleSection.getStringList("warnings")) {
            long seconds = Durations.parse(warning, Duration.ZERO).toSeconds();
            if (seconds > 0) {
                warnings.add((int) seconds);
            }
        }
        if (!scheduleSection.isSet("warnings")) {
            warnings.addAll(List.of(300, 60, 30, 10));
        }
        warnings.sort(Comparator.reverseOrder());
        boolean scheduleEnabled = scheduleSection.getBoolean("enabled", false);
        String scheduleArena = blankToNull(scheduleSection.getString("arena", spawn.arena() == null ? "" : spawn.arena()));
        if (scheduleEnabled && schedule.isEmpty()) {
            problems.add("schedule is enabled but has no times and no 'every'; it will never spawn");
        }
        if (scheduleEnabled && scheduleArena == null) {
            problems.add("schedule is enabled but has no arena; set schedule.arena or spawn.arena");
        }
        BossDefinition.Schedule scheduleSpec = new BossDefinition.Schedule(scheduleEnabled && !schedule.isEmpty()
                && scheduleArena != null, schedule, scheduleArena, Math.max(0, scheduleSection.getInt("min-players", 1)),
                List.copyOf(warnings), scheduleSection.getBoolean("skip-if-alive", true));

        RewardTable rewards = RewardTable.read(yaml.getConfigurationSection("rewards"), defaultMinPercent, problems, "rewards");

        ConfigurationSection dropSection = section(yaml, "drops");
        BossDefinition.Drops drops = new BossDefinition.Drops(dropSection.getBoolean("vanilla", false),
                Math.max(0, dropSection.getInt("xp", 100)), dropSection.getBoolean("minions", false));

        ItemSpec icon = ItemSpec.read(yaml.getConfigurationSection("menu-icon"), problems, "menu-icon");
        if (icon == null) {
            Material material = Material.matchMaterial(defaultEgg(type));
            icon = ItemSpec.simple(material == null ? Material.SKELETON_SKULL : material, null, List.of());
        }

        long abilityInterval = Math.max(10L, ticks(yaml.getString("ability-interval", "3s")));
        return new BossDefinition(id, yaml.getString("name", "<red>" + id), type, health, stats,
                EquipmentSet.read(yaml.getConfigurationSection("equipment"), problems, "equipment"),
                EffectSpec.parseAll(yaml.getStringList("effects"), -1, problems, "effects"),
                Set.copyOf(immunities), bar, List.copyOf(phases), List.copyOf(abilities), abilityInterval, aggro,
                spawn, egg, scheduleSpec, rewards, drops, icon, List.copyOf(yaml.getStringList("description")));
    }

    private static String defaultEgg(EntityType type) {
        return type.name() + "_SPAWN_EGG";
    }

    private static ConfigurationSection section(ConfigurationSection parent, String path) {
        ConfigurationSection section = parent.getConfigurationSection(path);
        return section == null ? parent.createSection(path) : section;
    }

    private static Double optional(ConfigurationSection section, String path) {
        if (section == null || !section.isSet(path)) {
            return null;
        }
        return section.getDouble(path);
    }

    private static long ticks(String raw) {
        return Durations.ticks(Durations.parse(raw, Duration.ZERO));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private static List<String> lines(ConfigurationSection section, String path) {
        if (section.isList(path)) {
            return List.copyOf(section.getStringList(path));
        }
        String value = section.getString(path);
        return value == null || value.isEmpty() ? List.of() : List.of(value);
    }
}
