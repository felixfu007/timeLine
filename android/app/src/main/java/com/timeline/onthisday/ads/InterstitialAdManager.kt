package com.timeline.onthisday.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads and shows the interstitial at the single natural break the app has: the user going *back*
 * from the detail screen to the list screen ([onReturnedFromDetailToList], driven by
 * [DetailToListReturnDetector] in MainActivity's NavHost).
 *
 * *When* is decided by [InterstitialFrequencyPolicy] ("只給高度投入者看插頁", 2026-12-02): ≥ 3
 * Detail → List returns in the current foreground session, max 1 per session, ≥ 3 min apart,
 * none in the first 24 h after install. See its kdoc.
 *
 * [onReturnedFromDetailToList] is fire-and-forget: the navigation has *already* happened when it's
 * called, so the user is never kept waiting on an ad — if nothing is ready (not loaded yet, load
 * failed, offline, no consent) it simply returns `false` and the list stays on screen. The ad,
 * when shown, covers the list screen the user just returned to. Never on app launch and never when
 * back would exit the app (neither produces a Detail → List destination change).
 *
 * It additionally refuses to show when a UMP consent / privacy-options form is up, ads may not be
 * requested, the Activity isn't RESUMED (back raced with going to background), or another
 * interstitial is already on screen.
 *
 * Preloading (don't waste requests): [preloadIfEligible] only loads once
 * [InterstitialFrequencyPolicy.shouldPreload] says the session is one return away from eligible
 * (2nd return), not at every app start like the first 0.10.0 build did — most visits are a single
 * Widget-tap → Detail → leave and would never use it. A loaded ad is discarded after
 * [MAX_AD_AGE_MILLIS] (AdMob interstitials expire after ~1 h; showing a stale one yields no
 * impression) — it may otherwise be reused in a later session. No load is retried in a loop (that
 * would hammer the network offline): the next attempt is simply the next Detail → List return.
 * After an interstitial is dismissed nothing is preloaded (cap is 1 per session; the next session
 * has to reach 2 returns again).
 *
 * Stuck-"showing" guard (QA H1): a Widget tap while the SDK's `AdActivity` is on top of our task
 * launches MainActivity with CLEAR_TOP|SINGLE_TOP (widget/HistoryWidget.kt), which finishes the
 * `AdActivity` from outside. The SDK isn't documented to call `onAdDismissedFullScreenContent` in
 * that case, so MainActivity reports its own pause/resume ([onHostPaused] / [onHostResumed]): the
 * host can only become RESUMED again once the full-screen ad is gone, so a resume after a pause
 * that happened while [isShowing] clears the flag. Without this a missed callback would block
 * interstitials for the rest of the process.
 *
 * Main-thread only (all callers are UI/SDK callbacks), so the plain fields need no synchronization.
 */
@Singleton
class InterstitialAdManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val frequencyPolicy: InterstitialFrequencyPolicy,
    private val consentManager: AdsConsentManager,
    private val mobileAdsInitializer: MobileAdsInitializer,
    private val monotonicClock: MonotonicClock
) {
    private var interstitialAd: InterstitialAd? = null
    private var loadedAtMillis: Long = 0L
    private var isLoading = false
    private var isShowing = false
    private var hostPausedWhileShowing = false

    /** Loads an interstitial if the session is close to eligible and none is loaded/loading. */
    fun preloadIfEligible() {
        discardIfExpired()
        if (!frequencyPolicy.shouldPreload()) return
        if (interstitialAd != null || isLoading || isShowing) return
        if (!consentManager.canRequestAds.value || !mobileAdsInitializer.isReady.value) return
        isLoading = true
        InterstitialAd.load(
            context,
            AdUnitIds.INTERSTITIAL,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    loadedAtMillis = monotonicClock.nowMillis()
                    isLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.d(TAG, "Interstitial failed to load (${error.code}): ${error.message}")
                    interstitialAd = null
                    isLoading = false
                }
            }
        )
    }

    /**
     * Called for every in-app Detail → List return. Counts it towards the session's engagement
     * rule, preloads when appropriate, and shows if everything allows it.
     *
     * @return `true` if an interstitial was actually handed to the SDK to show.
     */
    fun onReturnedFromDetailToList(activity: Activity): Boolean {
        frequencyPolicy.onDetailToListReturn()
        preloadIfEligible()
        Log.d(
            TAG,
            "Interstitial decision: ${frequencyPolicy.describe()} loaded=${interstitialAd != null} " +
                "loading=$isLoading showing=$isShowing"
        )

        val ad = interstitialAd ?: return false
        if (isShowing || consentManager.isConsentFlowInProgress || !consentManager.canRequestAds.value) return false
        val resumed = (activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: false
        if (!resumed || !frequencyPolicy.canShowNow()) return false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                frequencyPolicy.recordShown()
            }

            override fun onAdDismissedFullScreenContent() {
                isShowing = false
                hostPausedWhileShowing = false
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.d(TAG, "Interstitial failed to show (${error.code}): ${error.message}")
                isShowing = false
                hostPausedWhileShowing = false
                // Not recorded as shown, so the session is still eligible: try a fresh one for
                // the next return.
                preloadIfEligible()
            }
        }
        // An InterstitialAd object is single-use: drop our reference before showing.
        interstitialAd = null
        isShowing = true
        hostPausedWhileShowing = false
        ad.show(activity)
        return true
    }

    /** MainActivity.onPause — see "Stuck-showing guard" in the class kdoc. */
    fun onHostPaused() {
        if (isShowing) hostPausedWhileShowing = true
    }

    /** MainActivity.onResume — see "Stuck-showing guard" in the class kdoc. */
    fun onHostResumed() {
        if (isShowing && hostPausedWhileShowing) {
            Log.d(TAG, "Host resumed while an interstitial was marked showing; clearing the flag")
            isShowing = false
            hostPausedWhileShowing = false
        }
    }

    private fun discardIfExpired() {
        if (interstitialAd != null && monotonicClock.nowMillis() - loadedAtMillis >= MAX_AD_AGE_MILLIS) {
            interstitialAd = null
        }
    }

    private companion object {
        const val TAG = "InterstitialAds"

        /** A little under AdMob's ~1 h interstitial expiry, so we never show a dead one. */
        const val MAX_AD_AGE_MILLIS: Long = 55 * 60_000L
    }
}
