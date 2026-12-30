package com.slayertracker;

import com.google.gson.Gson;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReconciliationTest {
    private final Ledger.Data data = new Ledger.Data();
    private final Ledger ledger = new Ledger(data);
    private final KillEvidence evidence = new KillEvidence();
    private final Object npc = new Object();

    private void sample(int remaining, int points, int xp, int streak) {
        Ledger.Sample now = new Ledger.Sample("12:0:0", "bears", remaining, 10, points, xp, streak, 0, 0);
        ledger.update(now, evidence.sample(ledger.previous, now));
        data.validate();
    }

    private void death() {
        evidence.death(npc, "bear", ledger.evidenceTask().key);
    }

    private void verifyReward() {
        assertEquals(15, data.earned);
        assertEquals(1, data.completed);
        assertEquals(1, data.history.size());
        assertEquals(15, data.history.get(0).points);
        assertEquals(15, data.stats("bears").points);
        assertNull(data.pending);
    }

    @Test void pointsBeforeStreak() {
        sample(1, 100, 1000, 4);
        sample(0, 115, 1075, 4);
        assertEquals(0, data.stats("bears").points);
        assertTrue(data.history.isEmpty());
        sample(0, 115, 1075, 5);
        verifyReward();
        assertEquals(75, data.history.get(0).xp);
    }

    @Test void pointsBeforeCountAndStreak() {
        sample(1, 100, 1000, 4);
        sample(1, 115, 1000, 4);
        sample(0, 115, 1075, 5);
        verifyReward();
    }

    @Test void latePointsUpdateOneRecordAndLeavePublishedCopyAlone() {
        sample(1, 100, 1000, 4);
        sample(0, 100, 1075, 5);
        Ledger.Data published = data.sidebarCopy();
        sample(0, 115, 1075, 5);
        sample(0, 115, 1075, 5);
        verifyReward();
        assertEquals(0, published.history.get(0).points);
        assertEquals(0, published.tasks.get("bears").points);
        sample(0, 130, 1075, 5);
        assertEquals(15, data.history.get(0).points);
        assertEquals(30, data.earned);
    }

    @Test void noRewardCarryAcrossDataGapOrNewTask() {
        sample(1, 100, 1000, 4);
        sample(0, 100, 1075, 5);
        ledger.baseline(ledger.previous);
        sample(0, 115, 1075, 5);
        assertEquals(0, data.history.get(0).points);
        sample(1, 115, 1075, 5);
        sample(0, 115, 1150, 6);
        sample(8, 130, 1150, 6);
        assertEquals(0, data.history.get(1).points);
        assertEquals(30, data.earned);
    }

    @Test void stalePointsAndUnconfirmedEndAreNotRewards() {
        sample(2, 100, 1000, 4);
        sample(2, 115, 1000, 4);
        for (int i = 0; i < Ledger.WINDOW; i++) sample(2, 115, 1000, 4);
        sample(0, 115, 1100, 5);
        assertEquals(0, data.history.get(0).points);
        sample(1, 115, 1100, 5);
        sample(0, 130, 1100, 5);
        for (int i = 0; i < Ledger.WINDOW; i++) sample(0, 130, 1100, 5);
        assertNull(data.pending);
        assertEquals(1, data.history.size());
        assertEquals(0, data.stats("bears").points);
    }

    @Test void streakBeforeTaskDisappearsStillGetsLateRewardAndXp() {
        sample(1, 100, 1000, 4);
        evidence.damage(npc);
        sample(1, 100, 1000, 5);
        death();
        sample(0, 115, 1075, 5);
        verifyFinalKill();
    }

    @Test void xpWithoutDeathAfterCompletionIsNotBackfilled() {
        sample(1, 100, 1000, 4);
        sample(0, 115, 1000, 5);
        sample(0, 115, 2000, 5);
        assertEquals(0, data.history.get(0).xp);
        assertEquals(0, data.stats("bears").xp);
        assertEquals(0, data.stats("bears").kills);
    }

    @Test void ambiguousFinalDeathsDoNotTurnAStreakIntoAKill() {
        sample(1, 100, 1000, 4);
        evidence.damage(npc);
        death();
        Object other = new Object();
        evidence.damage(other);
        evidence.death(other, "bear", ledger.evidenceTask().key);
        sample(0, 115, 1075, 5);
        verifyReward();
        assertEquals(0, data.history.get(0).kills);
        assertEquals(75, data.history.get(0).xp);
    }

    @Test void delayedFinalXpUpdatesHistoryAndTotalsOnce() {
        sample(1, 100, 1000, 4);
        evidence.damage(npc);
        death();
        sample(0, 115, 1000, 5);
        sample(0, 115, 1075, 5);
        sample(0, 115, 2075, 5);
        verifyFinalKill();
    }

    @Test void finalDeathBeforeDelayedXpAndStreak() {
        sample(1, 100, 1000, 4);
        evidence.damage(npc);
        death();
        sample(0, 100, 1000, 4);
        sample(0, 100, 1075, 4);
        sample(0, 115, 1075, 5);
        verifyFinalKill();
    }

    @Test void xpAndDeathCanArriveOnSeparateTicksAfterCompletion() {
        sample(1, 100, 1000, 4);
        evidence.damage(npc);
        sample(0, 115, 1000, 5);
        sample(0, 115, 1075, 5);
        assertEquals(0, data.history.get(0).xp);
        death();
        sample(0, 115, 1075, 5);
        verifyFinalKill();
    }

    @Test void lateDeathCanUseDamageObservedBeforeCompletion() {
        sample(1, 100, 1000, 4);
        evidence.damage(npc);
        sample(0, 115, 1075, 5);
        death();
        sample(0, 115, 1075, 5);
        verifyFinalKill();
    }

    private void verifyFinalKill() {
        verifyReward();
        assertEquals(1, data.stats("bears").kills);
        assertEquals(1, data.stats("bears").monsters.get("bear"));
        assertEquals(75, data.stats("bears").xp);
        assertEquals(1, data.history.get(0).kills);
        assertEquals(75, data.history.get(0).xp);
        assertEquals(0, ledger.active.xp);
        Gson gson = new Gson();
        assertEquals(75, SlayerTrackerPlugin.decode(gson.toJson(data), gson).history.get(0).xp);
    }

    @Test void unrelatedXpIgnoredAndCreditsNeverCreateKills() {
        sample(5, 100, 1000, 4);
        sample(5, 100, 2000, 4);
        assertEquals(0, ledger.active.xp);
        assertTrue(data.tasks.isEmpty());
        sample(3, 100, 2075, 4);
        assertEquals(75, ledger.active.xp);
        assertEquals(75, data.stats("bears").xp);
        assertEquals(0, data.stats("bears").kills);
        sample(3, 100, 3075, 4);
        assertEquals(75, ledger.active.xp);
    }

    @Test void matchedDeathSupportsXpEvenWithoutCreditChange() {
        sample(5, 100, 1000, 4);
        evidence.damage(npc);
        death();
        sample(5, 100, 1075, 4);
        assertEquals(75, ledger.active.xp);
        assertEquals(1, ledger.active.kills);
    }

    @Test void multipleStreakChangesRemainUnassigned() {
        sample(1, 100, 1000, 4);
        sample(0, 115, 1075, 6);
        assertEquals(2, data.unassignedCompleted);
        assertTrue(data.history.isEmpty());
        assertEquals(0, data.stats("bears").points);
    }

    @Test void newAssignmentCannotConsumeOldEvidence() {
        sample(1, 100, 1000, 4);
        evidence.damage(npc);
        death();
        sample(0, 100, 1000, 4);
        sample(8, 100, 1075, 4);
        assertEquals(0, data.stats("bears").kills);
        assertEquals(0, ledger.active.xp);
        assertTrue(data.history.isEmpty());
    }

    @Test void historyBoundKeepsNewestCompletionsAndAllAggregates() {
        for (int i = 0; i < Ledger.HISTORY_LIMIT + 5; i++) {
            sample(1, 100, i * 10, i);
            sample(0, 100, i * 10 + (i < 5 ? 5 : 10), i + 1);
        }
        assertEquals(Ledger.HISTORY_LIMIT, data.history.size());
        assertEquals(10, data.history.get(0).xp);
        assertEquals(Ledger.HISTORY_LIMIT + 5, data.stats("bears").completed);
        assertEquals(1025, data.stats("bears").xp);
    }
}
