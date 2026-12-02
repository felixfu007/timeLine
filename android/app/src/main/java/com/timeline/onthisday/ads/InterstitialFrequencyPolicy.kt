package com.timeline.onthisday.ads

/**
 * Monotonic millisecond clock (production: `SystemClock.elapsedRealtime()`, see di/AdsModule.kt).
 * Used for everything measured *within* one process: the user changing the device clock /
 * timezone must neither unlock an early interstitial nor lock them out for hours.
 */
fun interface MonotonicClock {
    fun nowMillis(): Long
}

/**
 * Wall-clock milliseconds since the epoch (production: `System.currentTimeMillis()`). Only used
 * where a value has to survive process death or is defined by the OS in wall-clock terms: the
 * persisted "last interstitial shown" time and `PackageInfo.firstInstallTime`.
 */
fun interface WallClock {
    fun nowMillis(): Long
}

/**
 * Persists the wall-clock time of the last interstitial actually shown, so the 3-minute spacing
 * also holds across process death (production: SharedPreferences, [SharedPreferencesInterstitialShowHistoryStore]).
 */
interface InterstitialShowHistoryStore {
    fun lastShownWallClockMillis(): Long?
    fun setLastShownWallClockMillis(millis: Long)
}

/**
 * Frequency rule for the detail → list interstitial — "只給高度投入者看插頁" (user decision
 * 2026-12-02, replaces the first 0.10.0 rule "none in the first 60 s of the process, max 1 per
 * 3 min"). The app's value is the home-screen Widget: the typical visit is Widget tap → Detail →
 * read < 1 min → leave. Banners (list + detail) carry the revenue; an interstitial is only for a
 * user who is clearly browsing. Pure Kotlin with injected clocks / store so every rule is
 * JVM-unit-testable (InterstitialFrequencyPolicyTest) without the Ads SDK or a device.
 *
 * All of the following must hold for [canShowNow]:
 *
 * a. **Sessions.** A session is one foreground period of the app process. [onSessionStarted] is
 *    called from `ProcessLifecycleOwner` ON_START (TimelineApplication), i.e. when the first
 *    Activity of the process becomes visible — a launcher-icon tap, a Widget tap that brings the
 *    app forward, or returning from Recents. It is deliberately *not* tied to process start: the
 *    Widget's WorkManager jobs start the process in the background every 15 min (QA H2), which is
 *    exactly why the old "60 s after process start" grace was wrong and is gone entirely.
 *    `ProcessLifecycleOwner` delays ON_STOP by 700 ms, so an Activity recreate (language change,
 *    rotation) is not a new session; the interstitial's own `AdActivity` runs in this process, so
 *    showing it doesn't end the session either.
 * b. **Engagement.** At least [requiredReturnsPerSession] (3) Detail → List returns in this
 *    session ([onDetailToListReturn]); the earliest possible show is on returning from the 3rd
 *    detail screen. Widget-tap-only visits (Detail → leave) therefore never see one.
 * c. **Per-session cap.** At most one interstitial *shown* per session.
 * d. **Spacing.** At least [minIntervalMillis] (3 min) since the last interstitial *shown*, across
 *    sessions. Within a process the monotonic time of [recordShown] is authoritative. After
 *    process death that is lost, so the wall-clock time is also persisted ([historyStore]) and
 *    used as the fallback when this process hasn't shown one yet: blocked while
 *    `0 <= wallNow - persisted < 3 min`. A *negative* difference (device clock moved backwards)
 *    is treated as "long ago" rather than locking ads out until the clock catches up; a forward
 *    clock jump can at worst shorten one cross-process gap — acceptable for a 3-minute rule.
 * e. **Install grace.** None within [installGraceMillis] (24 h) of
 *    `PackageInfo.firstInstallTime` (wall clock; survives app updates, reset by reinstall). If the
 *    clock reads *before* the install time (clock moved back), it counts as still within the
 *    grace — the user-friendly direction.
 *
 * Only an interstitial that was actually *shown* ([recordShown], from
 * `onAdShowedFullScreenContent`) consumes (c) and (d); a failed show or a denied check doesn't.
 *
 * [shouldPreload] lets InterstitialAdManager avoid wasting ad requests: most sessions never get
 * close to 3 returns, and a loaded interstitial expires after ~1 h, so it only starts loading once
 * the session has reached [preloadAfterReturns] (2) returns — one detail screen of reading time
 * (usually well over the few seconds a load takes) before the earliest possible show.
 *
 * Called from the main thread in practice; `@Synchronized` anyway since ON_START and the nav
 * listener are different call sites and the cost is nil.
 */
class InterstitialFrequencyPolicy(
    private val monotonicClock: MonotonicClock,
    private val wallClock: WallClock,
    private val firstInstallWallClockMillis: Long,
    private val historyStore: InterstitialShowHistoryStore,
    private val minIntervalMillis: Long = DEFAULT_MIN_INTERVAL_MILLIS,
    private val installGraceMillis: Long = DEFAULT_INSTALL_GRACE_MILLIS,
    private val requiredReturnsPerSession: Int = DEFAULT_REQUIRED_RETURNS_PER_SESSION,
    private val preloadAfterReturns: Int = DEFAULT_PRELOAD_AFTER_RETURNS
) {
    private var returnsThisSession = 0
    private var shownThisSession = false
    private var lastShownMonotonicMillis: Long? = null

    /** (a) A new foreground session began: reset the per-session counters. */
    @Synchronized
    fun onSessionStarted() {
        returnsThisSession = 0
        shownThisSession = false
    }

    /** (b) The user went back from the detail screen to the list screen inside the app. */
    @Synchronized
    fun onDetailToListReturn() {
        returnsThisSession++
    }

    /** Whether it's worth having an interstitial loaded (see class kdoc). Ignores (d) on purpose:
     *  spacing may well have expired by the time the 3rd return happens. */
    @Synchronized
    fun shouldPreload(): Boolean =
        !shownThisSession && returnsThisSession >= preloadAfterReturns && !isWithinInstallGrace()

    @Synchronized
    fun canShowNow(): Boolean {
        if (shownThisSession) return false
        if (returnsThisSession < requiredReturnsPerSession) return false
        if (isWithinInstallGrace()) return false
        return isSpacingSatisfied()
    }

    @Synchronized
    fun recordShown() {
        shownThisSession = true
        lastShownMonotonicMillis = monotonicClock.nowMillis()
        historyStore.setLastShownWallClockMillis(wallClock.nowMillis())
    }

    /** For the per-return `InterstitialAds` debug log line QA reads (QA_PLAN_0.10.0.md 第 5 節). */
    @Synchronized
    fun describe(): String =
        "returns=$returnsThisSession shownThisSession=$shownThisSession " +
            "installGrace=${isWithinInstallGrace()} spacingOk=${isSpacingSatisfied()} " +
            "shouldPreload=${shouldPreload()} canShow=${canShowNow()}"

    private fun isWithinInstallGrace(): Boolean =
        wallClock.nowMillis() - firstInstallWallClockMillis < installGraceMillis

    private fun isSpacingSatisfied(): Boolean {
        val lastMonotonic = lastShownMonotonicMillis
        if (lastMonotonic != null) {
            return monotonicClock.nowMillis() - lastMonotonic >= minIntervalMillis
        }
        val lastWall = historyStore.lastShownWallClockMillis() ?: return true
        val elapsed = wallClock.nowMillis() - lastWall
        return elapsed < 0 || elapsed >= minIntervalMillis
    }

    companion object {
        const val DEFAULT_MIN_INTERVAL_MILLIS: Long = 3 * 60_000L
        const val DEFAULT_INSTALL_GRACE_MILLIS: Long = 24 * 60 * 60_000L
        const val DEFAULT_REQUIRED_RETURNS_PER_SESSION: Int = 3
        const val DEFAULT_PRELOAD_AFTER_RETURNS: Int = 2
    }
}
