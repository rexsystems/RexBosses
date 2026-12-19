package me.rexsystems.rexBosses.boss;

import me.rexsystems.rexBosses.ability.AbilityType;
import me.rexsystems.rexBosses.reward.RewardTier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Loads the example bosses shipped in the jar, so a typo in them fails the build instead of a server.
 * Lookups that need a running server (effects, enchantments) are allowed to report problems here.
 */
class BossLoaderTest {

    private static YamlConfiguration example(String name) throws Exception {
        try (InputStream in = BossLoaderTest.class.getResourceAsStream("/bosses/" + name + ".yml")) {
            assertNotNull(in, "missing example " + name);
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    private static List<String> serious(List<String> problems) {
        List<String> result = new ArrayList<>();
        for (String problem : problems) {
            if (!problem.contains("unknown effect") && !problem.contains("unknown enchantment")) {
                result.add(problem);
            }
        }
        return result;
    }

    private static BossDefinition load(String name, List<String> problems) throws Exception {
        BossLoader loader = new BossLoader(Logger.getLogger("test"), 3, ZoneId.of("UTC"));
        return loader.read(name, example(name), problems);
    }

    @Test
    void frostKing() throws Exception {
        List<String> problems = new ArrayList<>();
        BossDefinition boss = load("frost_king", problems);
        assertNotNull(boss, problems.toString());
        assertTrue(serious(problems).isEmpty(), serious(problems).toString());
        assertEquals(2500, boss.health(), 1e-9);
        assertEquals(2, boss.phases().size());
        assertEquals(60, boss.phases().get(0).threshold(), 1e-9);
        assertEquals(25, boss.phases().get(1).threshold(), 1e-9);
        assertEquals(4, boss.abilities().size());
        assertTrue(boss.abilities().stream().anyMatch(ability -> ability.type() == AbilityType.METEOR && ability.activeIn(2)
                && !ability.activeIn(0)));
        assertEquals(5, boss.rewards().tiers().size());
        assertEquals(RewardTier.Kind.RANK, boss.rewards().tiers().get(0).tier().kind());
        assertEquals(3, boss.rewards().tiers().get(0).items().size());
        assertEquals(RewardTier.Kind.LAST_HIT, boss.rewards().tiers().get(4).tier().kind());
        assertFalse(boss.schedule().enabled(), "example schedule is off by default");
        assertEquals(2, boss.schedule().schedule().times().size());
        assertEquals(36_000L, boss.spawn().despawnAfterTicks());
    }

    @Test
    void infernalGolem() throws Exception {
        List<String> problems = new ArrayList<>();
        BossDefinition boss = load("infernal_golem", problems);
        assertNotNull(boss, problems.toString());
        assertTrue(serious(problems).isEmpty(), serious(problems).toString());
        assertEquals(BossDefinition.AggroMode.TOP_DAMAGE, boss.aggro().mode());
        assertEquals(6, boss.abilities().size());
        assertEquals(50L, boss.abilityIntervalTicks());
        assertEquals(1, boss.rewards().tiers().get(2).rolls());
    }

    @Test
    void shadowReaper() throws Exception {
        List<String> problems = new ArrayList<>();
        BossDefinition boss = load("shadow_reaper", problems);
        assertNotNull(boss, problems.toString());
        assertTrue(serious(problems).isEmpty(), serious(problems).toString());
        assertEquals(BossDefinition.EmptyAction.DESPAWN, boss.spawn().emptyAction());
        assertTrue(boss.abilities().stream().anyMatch(ability -> ability.type() == AbilityType.SUMMON && ability.minion() != null));
        assertEquals(3, boss.rewards().tiers().get(0).tier().to());
    }

    @Test
    void brokenBossIsReported() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("type", "DIAMOND_BLOCK");
        List<String> problems = new ArrayList<>();
        BossLoader loader = new BossLoader(Logger.getLogger("test"), 3, ZoneId.of("UTC"));
        assertEquals(null, loader.read("broken", yaml, problems));
        assertFalse(problems.isEmpty());
    }

    @Test
    void badAbilitiesAndTiersAreSkipped() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("type", "ZOMBIE");
        yaml.set("abilities.dance.type", "DANCE");
        yaml.set("abilities.slam.type", "SHOCKWAVE");
        yaml.set("rewards.tiers.sometimes.money", 5);
        yaml.set("phases.bad.health-below", 150);
        List<String> problems = new ArrayList<>();
        BossLoader loader = new BossLoader(Logger.getLogger("test"), 3, ZoneId.of("UTC"));
        BossDefinition boss = loader.read("zombie", yaml, problems);
        assertNotNull(boss);
        assertEquals(1, boss.abilities().size());
        assertTrue(boss.rewards().isEmpty());
        assertTrue(boss.phases().isEmpty());
        assertEquals(3, serious(problems).size(), problems.toString());
    }
}
