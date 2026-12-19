package me.rexsystems.rexBosses.schedule;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * When a boss spawns by itself: at clock times on chosen days, or every fixed interval.
 */
public final class SpawnSchedule {

    private final List<LocalTime> times;
    private final Set<DayOfWeek> days;
    private final Duration interval;
    private final ZoneId zone;

    public SpawnSchedule(List<LocalTime> times, Set<DayOfWeek> days, Duration interval, ZoneId zone) {
        List<LocalTime> sorted = new ArrayList<>(times == null ? List.of() : times);
        sorted.sort(null);
        this.times = List.copyOf(sorted);
        this.days = days == null || days.isEmpty() ? EnumSet.allOf(DayOfWeek.class) : EnumSet.copyOf(days);
        this.interval = interval == null || interval.isNegative() || interval.isZero() ? null : interval;
        this.zone = zone == null ? ZoneId.systemDefault() : zone;
    }

    public boolean isInterval() {
        return interval != null && times.isEmpty();
    }

    public boolean isEmpty() {
        return times.isEmpty() && interval == null;
    }

    public List<LocalTime> times() {
        return times;
    }

    public Set<DayOfWeek> days() {
        return days;
    }

    public Duration interval() {
        return interval;
    }

    public ZoneId zone() {
        return zone;
    }

    /**
     * Next spawn strictly after {@code now}. For interval schedules, {@code anchor} is the first moment the
     * schedule started counting from (usually server start). Returns null when the schedule has nothing to do.
     */
    public Instant next(Instant now, Instant anchor) {
        if (now == null) {
            return null;
        }
        if (!times.isEmpty()) {
            ZonedDateTime current = now.atZone(zone);
            LocalDate date = current.toLocalDate();
            for (int offset = 0; offset <= 7; offset++) {
                LocalDate day = date.plusDays(offset);
                if (!days.contains(day.getDayOfWeek())) {
                    continue;
                }
                for (LocalTime time : times) {
                    Instant candidate = ZonedDateTime.of(day, time, zone).toInstant();
                    if (candidate.isAfter(now)) {
                        return candidate;
                    }
                }
            }
            return null;
        }
        if (interval != null) {
            Instant start = anchor == null ? now : anchor;
            if (start.isAfter(now)) {
                return start;
            }
            long intervalMillis = Math.max(1000L, interval.toMillis());
            long elapsed = now.toEpochMilli() - start.toEpochMilli();
            long steps = elapsed / intervalMillis + 1L;
            return Instant.ofEpochMilli(start.toEpochMilli() + steps * intervalMillis);
        }
        return null;
    }

    public static List<LocalTime> parseTimes(Collection<String> raw, List<String> problems) {
        List<LocalTime> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String value : raw) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String text = value.trim();
            if (text.length() == 4 && text.charAt(1) == ':') {
                text = "0" + text;
            }
            try {
                result.add(LocalTime.parse(text));
            } catch (DateTimeParseException failure) {
                if (problems != null) {
                    problems.add("bad time '" + value + "' (use HH:mm, like 18:30)");
                }
            }
        }
        return result;
    }

    public static Set<DayOfWeek> parseDays(Collection<String> raw, List<String> problems) {
        Set<DayOfWeek> result = EnumSet.noneOf(DayOfWeek.class);
        if (raw == null) {
            return result;
        }
        for (String value : raw) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String text = value.trim().toUpperCase(Locale.ROOT);
            if (text.equals("WEEKDAYS")) {
                result.addAll(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));
                continue;
            }
            if (text.equals("WEEKENDS") || text.equals("WEEKEND")) {
                result.add(DayOfWeek.SATURDAY);
                result.add(DayOfWeek.SUNDAY);
                continue;
            }
            DayOfWeek match = null;
            for (DayOfWeek day : DayOfWeek.values()) {
                if (day.name().equals(text) || (text.length() >= 3 && day.name().startsWith(text))) {
                    match = day;
                    break;
                }
            }
            if (match == null) {
                if (problems != null) {
                    problems.add("bad day '" + value + "'");
                }
            } else {
                result.add(match);
            }
        }
        return result;
    }
}
