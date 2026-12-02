package com.timeline.onthisday.ads

/**
 * Monotonic millisecond clock (production: `SystemClock.elapsedRealtime()`, see di/AdsModule.kt).
 * Deliberately *not* wall-clock time: the user changing the device clock / timezone must neither
 * unlock an early interstitial nor lock them out for hours.
 */
fun interface MonotonicClock {
    fun nowMillis(): Long
}

/**
 * Frequency cap for the detail → list interstitial (user decision "方案 B", 2026-12-02). Pure Kotlin
 * with an injected [clock] so the rules are JVM-unit-testable (InterstitialFrequencyPolicyTest)
 * without the Ads SDK or a device:
 *
 * 1. Never within [startupGraceMillis] (60 s) of *process start* — keeps the first minute of every
 *    session (including a cold start straight into the detail screen from the Widget) ad-free.
 *    Measured from [processStartMillis] (`Process.getStartElapsedRealtime()`), not from whenever
 *    this object happens to be constructed, so lazy Hilt construction can't shift the window.
 * 2. At most once per [minIntervalMillis] (3 min) — counted from the last interstitial that was
 *    actually *shown* ([recordShown] is called from `onAdShowedFullScreenContent`), so a show that
 *    fails doesn't burn the slot.
 *
 * The cap is per process (in-memory): a fresh process gets the 60 s grace anyway, which is the
 * stricter of the two rules right after a restart, so persisting [lastShownAtMillis] wouldn't
 * buy much.
 */
class InterstitialFrequencyPolicy(
    private val clock: MonotonicClock,
    private val processStartMillis: Long,
    private val minIntervalMillis: Long = DEFAULT_MIN_INTERVAL_MILLIS,
    private val startupGraceMillis: Long = DEFAULT_STARTUP_GRACE_MILLIS
) {
    private var lastShownAtMillis: Long? = null

    @Synchronized
    fun canShowNow(): Boolean {
        val now = clock.nowMillis()
        if (now - processStartMillis < startupGraceMillis) return false
        val lastShown = lastShownAtMillis ?: return true
        return now - lastShown >= minIntervalMillis
    }

    @Synchronized
    fun recordShown() {
        lastShownAtMillis = clock.nowMillis()
    }

    companion object {
        const val DEFAULT_MIN_INTERVAL_MILLIS: Long = 3 * 60_000L
        const val DEFAULT_STARTUP_GRACE_MILLIS: Long = 60_000L
    }
}
