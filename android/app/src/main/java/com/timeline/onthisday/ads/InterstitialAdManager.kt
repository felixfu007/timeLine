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
 * Preloads one interstitial and shows it at the single natural break the app has: the user going
 * *back* from the detail screen to the list screen (wired in MainActivity's NavHost via a
 * destination-changed listener, so the TopAppBar "←" button, the system back button and the
 * predictive back gesture are all covered identically).
 *
 * [maybeShowAfterReturningToList] is fire-and-forget: the navigation has *already* happened when
 * it's called, so the user is never kept waiting on an ad — if nothing is ready (still loading,
 * load failed, offline, no consent) it simply returns `false` and the list stays on screen.
 * The ad, when shown, therefore covers the list screen the user just returned to.
 *
 * It refuses to show when:
 * - [InterstitialFrequencyPolicy] says no (first 60 s of the process, or < 3 min since the last one);
 * - a UMP consent / privacy-options form is up ([AdsConsentManager.isConsentFlowInProgress]);
 * - ads may not be requested ([AdsConsentManager.canRequestAds]) or the SDK isn't initialized;
 * - the Activity isn't RESUMED (e.g. the back navigation raced with the app going to background);
 * - another interstitial is already on screen.
 *
 * Never shown on app launch (the only trigger is a detail → list back navigation, and the 60 s
 * grace covers a cold start straight into detail from the Widget) and never when back would exit
 * the app (that doesn't produce a detail → list destination change at all).
 *
 * After an ad is dismissed or fails to show, the next one is preloaded. A failed *load* is not
 * retried in a loop (that would hammer the network offline); the next [preload] attempt happens on
 * the next detail → list transition, or the next process start.
 *
 * Main-thread only (all callers are UI/SDK callbacks), so the plain fields need no synchronization.
 */
@Singleton
class InterstitialAdManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val frequencyPolicy: InterstitialFrequencyPolicy,
    private val consentManager: AdsConsentManager,
    private val mobileAdsInitializer: MobileAdsInitializer
) {
    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var isShowing = false

    fun preload() {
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

    /** @return `true` if an interstitial was actually handed to the SDK to show. */
    fun maybeShowAfterReturningToList(activity: Activity): Boolean {
        val ad = interstitialAd
        if (ad == null) {
            preload()
            return false
        }
        if (isShowing || consentManager.isConsentFlowInProgress || !consentManager.canRequestAds.value) return false
        val resumed = (activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: false
        if (!resumed || !frequencyPolicy.canShowNow()) return false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                frequencyPolicy.recordShown()
            }

            override fun onAdDismissedFullScreenContent() {
                isShowing = false
                preload()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.d(TAG, "Interstitial failed to show (${error.code}): ${error.message}")
                isShowing = false
                preload()
            }
        }
        // An InterstitialAd object is single-use: drop our reference before showing so the
        // preload() calls above fetch a fresh one.
        interstitialAd = null
        isShowing = true
        ad.show(activity)
        return true
    }

    private companion object {
        const val TAG = "InterstitialAds"
    }
}
