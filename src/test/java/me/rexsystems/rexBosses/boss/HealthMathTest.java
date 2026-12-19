package me.rexsystems.rexBosses.boss;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HealthMathTest {

    @Test
    void smallPoolsMatchRealHealth() {
        double max = HealthMath.entityMaxFor(300);
        assertEquals(300, max, 1e-9);
        assertEquals(150, HealthMath.entityHealthFor(150, 300, max), 1e-9);
    }

    @Test
    void bigPoolsScaleDown() {
        double max = HealthMath.entityMaxFor(50_000);
        assertEquals(HealthMath.ENTITY_HEALTH_CAP, max, 1e-9);
        assertEquals(500, HealthMath.entityHealthFor(25_000, 50_000, max), 1e-9);
    }

    @Test
    void neverDropsToZeroWhileAlive() {
        assertEquals(0.5, HealthMath.entityHealthFor(0.01, 50_000, 1000), 1e-9);
        assertEquals(0, HealthMath.entityHealthFor(0, 50_000, 1000), 1e-9);
    }

    @Test
    void healAmounts() {
        assertEquals(500, HealthMath.amount("10%", 5000), 1e-9);
        assertEquals(40, HealthMath.amount("40", 5000), 1e-9);
        assertEquals(0, HealthMath.amount("lots", 5000), 1e-9);
    }

    @Test
    void phases() {
        double[] thresholds = {70, 35};
        assertEquals(0, HealthMath.phaseFor(100, thresholds));
        assertEquals(0, HealthMath.phaseFor(70.5, thresholds));
        assertEquals(1, HealthMath.phaseFor(70, thresholds));
        assertEquals(1, HealthMath.phaseFor(36, thresholds));
        assertEquals(2, HealthMath.phaseFor(10, thresholds));
        assertEquals(0, HealthMath.phaseFor(10, new double[0]));
    }

    @Test
    void percentIsClamped() {
        assertEquals(100, HealthMath.percent(200, 100), 1e-9);
        assertEquals(0, HealthMath.percent(-5, 100), 1e-9);
        assertEquals(0, HealthMath.percent(5, 0), 1e-9);
    }
}
