package com.timeline.onthisday.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterstitialFrequencyPolicyTest {

    /** Manually-advanced monotonic clock; starts at an arbitrary non-zero boot-relative time. */
    private class FakeClock(var now: Long = 1_000_000L) : MonotonicClock {
        override fun nowMillis(): Long = now
        fun advanceBy(millis: Long) {
            now += millis
        }
    }

    private val clock = FakeClock()
    private val processStart = clock.now
    private val policy = InterstitialFrequencyPolicy(clock = clock, processStartMillis = processStart)

    @Test
    fun blockedRightAtProcessStart() {
        assertFalse(policy.canShowNow())
    }

    @Test
    fun blockedJustBeforeStartupGraceEnds() {
        clock.advanceBy(59_999)
        assertFalse(policy.canShowNow())
    }

    @Test
    fun allowedOnceStartupGraceHasPassedAndNothingShownYet() {
        clock.advanceBy(60_000)
        assertTrue(policy.canShowNow())
    }

    @Test
    fun graceIsMeasuredFromProcessStartNotFromPolicyConstruction() {
        // Hilt constructs the singleton lazily — e.g. 2 minutes into the process.
        clock.advanceBy(120_000)
        val lateConstructed = InterstitialFrequencyPolicy(clock = clock, processStartMillis = processStart)
        assertTrue(lateConstructed.canShowNow())
    }

    @Test
    fun blockedForThreeMinutesAfterAShow() {
        clock.advanceBy(60_000)
        policy.recordShown()

        clock.advanceBy(1)
        assertFalse(policy.canShowNow())
        clock.advanceBy(3 * 60_000L - 2)
        assertFalse(policy.canShowNow())
    }

    @Test
    fun allowedAgainExactlyThreeMinutesAfterAShow() {
        clock.advanceBy(60_000)
        policy.recordShown()

        clock.advanceBy(3 * 60_000L)
        assertTrue(policy.canShowNow())
    }

    @Test
    fun capRestartsFromTheMostRecentShow() {
        clock.advanceBy(60_000)
        policy.recordShown()
        clock.advanceBy(3 * 60_000L)
        policy.recordShown()

        clock.advanceBy(2 * 60_000L)
        assertFalse(policy.canShowNow())
        clock.advanceBy(60_000L)
        assertTrue(policy.canShowNow())
    }

    @Test
    fun checkingWithoutShowingDoesNotConsumeTheSlot() {
        // A failed show / a denied check must not start the 3-minute cooldown.
        clock.advanceBy(60_000)
        assertTrue(policy.canShowNow())
        assertTrue(policy.canShowNow())
    }

    @Test
    fun customIntervalsAreRespected() {
        val custom = InterstitialFrequencyPolicy(
            clock = clock,
            processStartMillis = processStart,
            minIntervalMillis = 10,
            startupGraceMillis = 5
        )
        assertFalse(custom.canShowNow())
        clock.advanceBy(5)
        assertTrue(custom.canShowNow())
        custom.recordShown()
        clock.advanceBy(9)
        assertFalse(custom.canShowNow())
        clock.advanceBy(1)
        assertTrue(custom.canShowNow())
    }
}
