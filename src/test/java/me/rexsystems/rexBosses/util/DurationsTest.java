package me.rexsystems.rexBosses.util;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DurationsTest {

    @Test
    void parsesUnits() {
        assertEquals(Duration.ofSeconds(90), Durations.parse("90", null));
        assertEquals(Duration.ofSeconds(45), Durations.parse("45s", null));
        assertEquals(Duration.ofMinutes(10), Durations.parse("10m", null));
        assertEquals(Duration.ofMinutes(90), Durations.parse("1h30m", null));
        assertEquals(Duration.ofDays(2), Durations.parse("2d", null));
        assertEquals(Duration.ofMillis(1500), Durations.parse("1.5s", null));
        assertEquals(Duration.ofMillis(250), Durations.parse("250ms", null));
        assertEquals(Duration.ofMillis(1000), Durations.parse("20t", null));
        assertEquals(Duration.ZERO, Durations.parse("off", null));
    }

    @Test
    void fallsBack() {
        Duration fallback = Duration.ofSeconds(7);
        assertEquals(fallback, Durations.parse("soon", fallback));
        assertEquals(fallback, Durations.parse("", fallback));
        assertEquals(fallback, Durations.parse(null, fallback));
        assertEquals(fallback, Durations.parse("5x", fallback));
    }

    @Test
    void formats() {
        assertEquals("12s", Durations.format(Duration.ofSeconds(12)));
        assertEquals("3m 20s", Durations.format(Duration.ofSeconds(200)));
        assertEquals("1h 5m", Durations.format(Duration.ofMinutes(65)));
        assertEquals("2d 3h", Durations.format(Duration.ofHours(51)));
        assertEquals("0s", Durations.format(Duration.ZERO));
        assertEquals(20L, Durations.ticks(Duration.ofSeconds(1)));
    }

    @Test
    void compactNumbers() {
        assertEquals("950", Numbers.compact(950));
        assertEquals("12.5K", Numbers.compact(12_500));
        assertEquals("3.2M", Numbers.compact(3_200_000));
        assertEquals("1,234", Numbers.whole(1234.4));
    }
}
