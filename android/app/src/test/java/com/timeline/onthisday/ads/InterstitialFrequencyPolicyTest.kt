package com.timeline.onthisday.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rules a–e of [InterstitialFrequencyPolicy] ("只給高度投入者看插頁", 2026-12-02): session reset,
 * ≥ 3 Detail → List returns, 1 per session, ≥ 3 min spacing (in-process and across process death
 * via the persisted wall-clock time), 24 h install grace — plus the preload gate.
 */
class InterstitialFrequencyPolicyTest {

    /** One manually-advanced "device": a monotonic clock (reset by "reboot"/process start is not
     *  modelled — it only ever moves forward) and an independently settable wall clock. */
    private class FakeClocks(var monotonic: Long = 5_000_000L, var wall: Long = INSTALL_TIME + 2 * DAY) {
        val monotonicClock = MonotonicClock { monotonic }
        val wallClock = WallClock { wall }
        fun advanceBy(millis: Long) {
            monotonic += millis
            wall += millis
        }
    }

    private class FakeHistoryStore(var value: Long? = null) : InterstitialShowHistoryStore {
        override fun lastShownWallClockMillis(): Long? = value
        override fun setLastShownWallClockMillis(millis: Long) {
            value = millis
        }
    }

    private val clocks = FakeClocks()
    private val store = FakeHistoryStore()

    /** A policy as a fresh process would construct it (Hilt singleton per process). */
    private fun newProcessPolicy() = InterstitialFrequencyPolicy(
        monotonicClock = clocks.monotonicClock,
        wallClock = clocks.wallClock,
        firstInstallWallClockMillis = INSTALL_TIME,
        historyStore = store
    )

    private val policy = newProcessPolicy().also { it.onSessionStarted() }

    private fun InterstitialFrequencyPolicy.returns(count: Int) = repeat(count) { onDetailToListReturn() }

    // --- (b) engagement: >= 3 returns in the session ---

    @Test
    fun blockedWithNoReturns() {
        assertFalse(policy.canShowNow())
    }

    @Test
    fun blockedAfterFirstAndSecondReturn() {
        policy.returns(1)
        assertFalse(policy.canShowNow())
        policy.returns(1)
        assertFalse(policy.canShowNow())
    }

    @Test
    fun allowedOnThirdReturn() {
        policy.returns(3)
        assertTrue(policy.canShowNow())
    }

    @Test
    fun stillAllowedAfterMoreReturnsIfNothingShownYet() {
        // e.g. the ad wasn't loaded on the 3rd return — the 4th/5th may still show it.
        policy.returns(5)
        assertTrue(policy.canShowNow())
    }

    // --- (a) session reset ---

    @Test
    fun newSessionResetsReturnCount() {
        policy.returns(2)
        policy.onSessionStarted()
        policy.returns(1)
        assertFalse(policy.canShowNow())
        policy.returns(2)
        assertTrue(policy.canShowNow())
    }

    @Test
    fun returnsBeforeAnyForegroundStartDoNotCarryOver() {
        // Process started by WorkManager in the background: no session yet, counters at zero.
        val bgProcess = newProcessPolicy()
        bgProcess.returns(2)
        bgProcess.onSessionStarted()
        bgProcess.returns(2)
        assertFalse(bgProcess.canShowNow())
    }

    // --- (c) at most one per session ---

    @Test
    fun atMostOnePerSessionEvenAfterSpacingExpires() {
        policy.returns(3)
        policy.recordShown()
        clocks.advanceBy(60 * MINUTE)
        policy.returns(10)
        assertFalse(policy.canShowNow())
    }

    @Test
    fun checkingWithoutShowingDoesNotConsumeTheSessionSlot() {
        // A denied check / failed show must not count as shown.
        policy.returns(3)
        assertTrue(policy.canShowNow())
        assertTrue(policy.canShowNow())
        policy.returns(1)
        assertTrue(policy.canShowNow())
    }

    @Test
    fun nextSessionCanShowAgainOnceSpacingAndReturnsAreMet() {
        policy.returns(3)
        policy.recordShown()
        clocks.advanceBy(5 * MINUTE)
        policy.onSessionStarted()
        policy.returns(3)
        assertTrue(policy.canShowNow())
    }

    // --- (d) 3-minute spacing across sessions ---

    @Test
    fun spacingBlocksNextSessionWithinThreeMinutes() {
        policy.returns(3)
        policy.recordShown()
        clocks.advanceBy(30_000)
        policy.onSessionStarted() // Home → Widget tap
        policy.returns(3)
        assertFalse(policy.canShowNow())
        clocks.advanceBy(3 * MINUTE - 30_000 - 1)
        assertFalse(policy.canShowNow())
        clocks.advanceBy(1)
        assertTrue(policy.canShowNow())
    }

    @Test
    fun inProcessSpacingUsesMonotonicClockNotWallClock() {
        policy.returns(3)
        policy.recordShown()
        policy.onSessionStarted()
        policy.returns(3)
        // User sets the device clock forward by an hour: must not unlock early.
        clocks.wall += 60 * MINUTE
        clocks.monotonic += MINUTE
        assertFalse(policy.canShowNow())
        // And setting it back must not lock out beyond 3 monotonic minutes.
        // (Net wall clock stays > install + 24 h so rule (e) doesn't interfere.)
        clocks.wall -= 90 * MINUTE
        clocks.monotonic += 2 * MINUTE
        assertTrue(policy.canShowNow())
    }

    @Test
    fun recordShownPersistsWallClockTime() {
        assertNull(store.value)
        policy.returns(3)
        policy.recordShown()
        assertEquals(clocks.wall, store.value)
    }

    @Test
    fun spacingSurvivesProcessDeathViaPersistedWallClock() {
        policy.returns(3)
        policy.recordShown()
        clocks.advanceBy(MINUTE)

        val restarted = newProcessPolicy()
        restarted.onSessionStarted()
        restarted.returns(3)
        assertFalse(restarted.canShowNow())
        clocks.advanceBy(2 * MINUTE - 1)
        assertFalse(restarted.canShowNow())
        clocks.advanceBy(1)
        assertTrue(restarted.canShowNow())
    }

    @Test
    fun persistedTimeInTheFutureDoesNotLockAdsOut() {
        // Clock moved backwards since the last show in a previous process.
        store.value = clocks.wall + 60 * MINUTE
        val restarted = newProcessPolicy()
        restarted.onSessionStarted()
        restarted.returns(3)
        assertTrue(restarted.canShowNow())
    }

    // --- (e) 24 h install grace ---

    @Test
    fun blockedJustBeforeInstallGraceEnds() {
        clocks.wall = INSTALL_TIME + DAY - 1
        policy.returns(3)
        assertFalse(policy.canShowNow())
    }

    @Test
    fun allowedExactlyWhenInstallGraceEnds() {
        clocks.wall = INSTALL_TIME + DAY
        policy.returns(3)
        assertTrue(policy.canShowNow())
    }

    @Test
    fun clockBeforeInstallTimeCountsAsWithinGrace() {
        clocks.wall = INSTALL_TIME - MINUTE
        policy.returns(3)
        assertFalse(policy.canShowNow())
    }

    // --- preload gate ---

    @Test
    fun preloadOnlyFromSecondReturn() {
        assertFalse(policy.shouldPreload())
        policy.returns(1)
        assertFalse(policy.shouldPreload())
        policy.returns(1)
        assertTrue(policy.shouldPreload())
    }

    @Test
    fun noPreloadAfterShownThisSessionOrDuringInstallGrace() {
        policy.returns(3)
        policy.recordShown()
        assertFalse(policy.shouldPreload())

        clocks.wall = INSTALL_TIME + MINUTE
        val fresh = newProcessPolicy()
        fresh.onSessionStarted()
        fresh.returns(2)
        assertFalse(fresh.shouldPreload())
    }

    // --- H4 + full flows with the route detector ---

    @Test
    fun widgetTapIntoAnotherDetailIsNotCountedAsAReturn() {
        val detector = DetailToListReturnDetector(detailRoute = DETAIL, listRoute = LIST)
        fun go(route: String) {
            if (detector.onDestinationChanged(route)) policy.onDetailToListReturn()
        }
        go(LIST)
        go(DETAIL); go(LIST) // return 1
        go(DETAIL); go(LIST) // return 2
        go(DETAIL)           // on Detail A
        go(DETAIL)           // Widget tap → navigate(Detail B) { popUpTo(List) }: only B is dispatched
        assertFalse(policy.canShowNow())
        go(LIST)             // back from B: return 3
        assertTrue(policy.canShowNow())
    }

    private companion object {
        const val MINUTE = 60_000L
        const val DAY = 24 * 60 * MINUTE
        const val INSTALL_TIME = 1_780_000_000_000L
        const val LIST = "list"
        const val DETAIL = "detail/{eventId}"
    }
}
