package me.rexsystems.rexBosses.schedule;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnScheduleTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");

    private static Instant at(int year, int month, int day, int hour, int minute) {
        return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZONE).toInstant();
    }

    @Test
    void nextTimeToday() {
        SpawnSchedule schedule = new SpawnSchedule(SpawnSchedule.parseTimes(List.of("21:00", "12:00", "18:00"), null),
                Set.of(), null, ZONE);
        // Saturday 19 December 2026, 13:00
        assertEquals(at(2026, 12, 19, 18, 0), schedule.next(at(2026, 12, 19, 13, 0), null));
    }

    @Test
    void rollsOverToTomorrow() {
        SpawnSchedule schedule = new SpawnSchedule(SpawnSchedule.parseTimes(List.of("12:00"), null),
                Set.of(), null, ZONE);
        assertEquals(at(2026, 12, 20, 12, 0), schedule.next(at(2026, 12, 19, 12, 0), null));
    }

    @Test
    void respectsDays() {
        SpawnSchedule schedule = new SpawnSchedule(SpawnSchedule.parseTimes(List.of("20:00"), null),
                SpawnSchedule.parseDays(List.of("fri"), null), null, ZONE);
        // From Saturday the next Friday is 25 December.
        assertEquals(at(2026, 12, 25, 20, 0), schedule.next(at(2026, 12, 19, 9, 0), null));
    }

    @Test
    void weekendShortcut() {
        Set<DayOfWeek> days = SpawnSchedule.parseDays(List.of("weekends"), null);
        assertEquals(Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), days);
        assertEquals(5, SpawnSchedule.parseDays(List.of("weekdays"), null).size());
    }

    @Test
    void intervalCountsFromAnchor() {
        SpawnSchedule schedule = new SpawnSchedule(List.of(), Set.of(), Duration.ofHours(2), ZONE);
        Instant anchor = at(2026, 12, 19, 10, 0);
        assertTrue(schedule.isInterval());
        assertEquals(at(2026, 12, 19, 12, 0), schedule.next(at(2026, 12, 19, 10, 0), anchor));
        assertEquals(at(2026, 12, 19, 14, 0), schedule.next(at(2026, 12, 19, 13, 59), anchor));
        assertEquals(at(2026, 12, 19, 16, 0), schedule.next(at(2026, 12, 19, 14, 0), anchor));
    }

    @Test
    void reportsBadInput() {
        List<String> problems = new ArrayList<>();
        SpawnSchedule.parseTimes(List.of("25:99", "9:30"), problems);
        SpawnSchedule.parseDays(List.of("funday"), problems);
        assertEquals(2, problems.size());
        assertEquals(1, SpawnSchedule.parseTimes(List.of("9:30"), null).size());
    }

    @Test
    void emptyScheduleHasNoNext() {
        SpawnSchedule schedule = new SpawnSchedule(List.of(), Set.of(), null, ZONE);
        assertTrue(schedule.isEmpty());
        assertNull(schedule.next(Instant.now(), null));
    }
}
