package me.rexsystems.rexBosses.reward;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RewardTierTest {

    @Test
    void singlePlace() {
        RewardTier tier = RewardTier.parse("1");
        assertEquals(RewardTier.Kind.RANK, tier.kind());
        assertTrue(tier.matches(1, true, false));
        assertFalse(tier.matches(2, true, false));
    }

    @Test
    void rangeAndOpenEnded() {
        RewardTier range = RewardTier.parse("4-10");
        assertTrue(range.matches(4, true, false));
        assertTrue(range.matches(10, true, false));
        assertFalse(range.matches(11, true, false));
        assertFalse(range.matches(3, true, false));

        RewardTier open = RewardTier.parse("11+");
        assertTrue(open.matches(500, true, false));
        assertFalse(open.matches(10, true, false));

        RewardTier top = RewardTier.parse("top-3");
        assertEquals(1, top.from());
        assertEquals(3, top.to());
        assertTrue(RewardTier.parse("TOP5").matches(5, true, false));
    }

    @Test
    void rankNeedsParticipation() {
        assertFalse(RewardTier.parse("1").matches(1, false, false));
    }

    @Test
    void participantsAndLastHit() {
        RewardTier all = RewardTier.parse("participants");
        assertTrue(all.matches(99, true, false));
        assertFalse(all.matches(0, false, false));

        RewardTier last = RewardTier.parse("last_hit");
        assertEquals(RewardTier.Kind.LAST_HIT, last.kind());
        assertTrue(last.matches(0, false, true));
        assertFalse(last.matches(1, true, false));
        assertEquals(RewardTier.Kind.LAST_HIT, RewardTier.parse("killer").kind());
    }

    @Test
    void rejectsNonsense() {
        assertNull(RewardTier.parse(""));
        assertNull(RewardTier.parse("abc"));
        assertNull(RewardTier.parse("0"));
        assertNull(RewardTier.parse("5-2"));
        assertNull(RewardTier.parse(null));
    }

    @Test
    void ordersRanksBeforeOthers() {
        assertTrue(RewardTier.parse("2-3").order() < RewardTier.parse("participants").order());
        assertTrue(RewardTier.parse("participants").order() < RewardTier.parse("last-hit").order());
    }
}
