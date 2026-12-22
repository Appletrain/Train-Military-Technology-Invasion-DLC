package io.qihai.role;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AndersonFactionFollowTest {

    @Test
    void independentWinDetectsCustomNeutral() {
        var snap = new AndersonFactionFollow.FactionSnapshot(
                false, false, true, false, false, false, false);
        assertTrue(snap.independentWin());
        assertFalse(snap.killerAligned());
        assertFalse(snap.innocentAligned());
    }

    @Test
    void killerAndInnocentAreTeamAligned() {
        var killer = new AndersonFactionFollow.FactionSnapshot(
                false, true, false, false, false, false, true);
        assertFalse(killer.independentWin());
        assertTrue(killer.killerAligned());

        var innocent = new AndersonFactionFollow.FactionSnapshot(
                true, false, false, false, false, false, false);
        assertFalse(innocent.independentWin());
        assertTrue(innocent.innocentAligned());

        var sheriff = new AndersonFactionFollow.FactionSnapshot(
                true, false, false, true, false, false, false);
        assertFalse(sheriff.independentWin());
        assertTrue(sheriff.innocentAligned());
    }
}
