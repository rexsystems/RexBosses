package me.rexsystems.rexBosses.damage;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageTrackerTest {

    private final UUID alex = UUID.randomUUID();
    private final UUID sam = UUID.randomUUID();
    private final UUID kim = UUID.randomUUID();

    @Test
    void ranksByDamageAndAddsUpHits() {
        DamageTracker tracker = new DamageTracker();
        tracker.record(alex, "Alex", 10, 1);
        tracker.record(sam, "Sam", 25, 2);
        tracker.record(alex, "Alex", 20, 3);
        tracker.record(kim, "Kim", 5, 4);

        List<DamageTracker.Ranked> ranking = tracker.ranking();
        assertEquals(3, ranking.size());
        assertEquals(alex, ranking.get(0).player());
        assertEquals(30, ranking.get(0).damage(), 1e-9);
        assertEquals(2, ranking.get(0).hits());
        assertEquals(sam, ranking.get(1).player());
        assertEquals(kim, ranking.get(2).player());
        assertEquals(60, tracker.total(), 1e-9);
        assertEquals(50, tracker.percentOf(alex), 1e-9);
        assertEquals(2, tracker.rankOf(sam));
        assertEquals(0, tracker.rankOf(UUID.randomUUID()));
    }

    @Test
    void tieGoesToWhoeverHitFirst() {
        DamageTracker tracker = new DamageTracker();
        tracker.record(sam, "Sam", 10, 5);
        tracker.record(alex, "Alex", 10, 9);
        assertEquals(sam, tracker.ranking().get(0).player());
    }

    @Test
    void remembersLastHitter() {
        DamageTracker tracker = new DamageTracker();
        tracker.record(sam, "Sam", 10, 1);
        tracker.record(alex, "Alex", 1, 2);
        assertEquals(alex, tracker.lastHitter());
        assertEquals("Alex", tracker.lastHitterName());
    }

    @Test
    void ignoresBadAmounts() {
        DamageTracker tracker = new DamageTracker();
        tracker.record(alex, "Alex", 0, 1);
        tracker.record(alex, "Alex", -4, 1);
        tracker.record(alex, "Alex", Double.NaN, 1);
        tracker.record(alex, "Alex", Double.POSITIVE_INFINITY, 1);
        tracker.record(null, "Nobody", 5, 1);
        assertTrue(tracker.isEmpty());
        assertEquals(0, tracker.percentOf(alex), 1e-9);
    }

    @Test
    void clearResetsEverything() {
        DamageTracker tracker = new DamageTracker();
        tracker.record(alex, "Alex", 10, 1);
        tracker.clear();
        assertTrue(tracker.isEmpty());
        assertEquals(0, tracker.total(), 1e-9);
        assertEquals(null, tracker.lastHitter());
    }
}
