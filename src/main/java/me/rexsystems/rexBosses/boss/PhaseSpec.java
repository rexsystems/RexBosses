package me.rexsystems.rexBosses.boss;

import me.rexsystems.rexBosses.util.Durations;
import me.rexsystems.rexBosses.util.Effects;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.configuration.ConfigurationSection;

import java.time.Duration;
import java.util.List;

/**
 * A phase starts once the boss drops to {@code health-below} percent. Phases only move forward, so healing never
 * sends the boss back to an easier phase.
 */
public record PhaseSpec(int number, double threshold, String name, List<String> messages, String title,
                        String subtitle, Effects.SoundSpec sound, BossBar.Color barColor, List<EffectSpec> effects,
                        double speedMultiplier, double damageMultiplier, MinionSpec summon, int summonCount,
                        int shieldTicks, String heal, List<String> commands) {

    public static PhaseSpec read(int number, ConfigurationSection section, List<String> problems, String where) {
        double threshold = section.getDouble("health-below", section.getDouble("health", -1));
        if (threshold <= 0 || threshold >= 100) {
            problems.add(where + ": health-below must be between 1 and 99");
            return null;
        }
        BossBar.Color color = BossDefinition.barColor(section.getString("bar-color"), null);
        MinionSpec summon = null;
        int summonCount = 0;
        if (section.isConfigurationSection("summon")) {
            ConfigurationSection summonSection = section.getConfigurationSection("summon");
            summon = MinionSpec.read(summonSection, problems, where + ".summon");
            summonCount = Math.max(1, summonSection.getInt("count", 3));
        }
        Duration shield = Durations.parse(section.getString("shield", "0"), Duration.ZERO);
        return new PhaseSpec(number, threshold, section.getString("name", "Phase " + (number + 1)),
                section.isList("message") ? List.copyOf(section.getStringList("message"))
                        : section.isString("message") ? List.of(section.getString("message")) : List.of(),
                section.getString("title", ""), section.getString("subtitle", ""),
                Effects.SoundSpec.parse(section.getString("sound", "entity.wither.spawn"), 2F, 1F),
                color,
                EffectSpec.parseAll(section.getStringList("effects"), -1, problems, where),
                Math.max(0.1D, section.getDouble("speed-multiplier", 1D)),
                Math.max(0D, section.getDouble("damage-multiplier", 1D)),
                summon, summonCount,
                (int) Durations.ticks(shield),
                section.getString("heal", ""),
                List.copyOf(section.getStringList("commands")));
    }
}
