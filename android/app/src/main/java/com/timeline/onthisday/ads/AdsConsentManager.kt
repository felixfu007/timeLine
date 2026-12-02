package com.timeline.onthisday.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.timeline.onthisday.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Google User Messaging Platform (UMP) wrapper — the gate in front of *every* ad request, following
 * Google's current Android guidance (developers.google.com/admob/android/privacy):
 *
 * - [gatherConsent] runs on every MainActivity creation: `requestConsentInfoUpdate` →
 *   `loadAndShowConsentFormIfRequired` (shows a form only where one is legally required — EEA/UK/
 *   CH, regulated US states — and only if the user hasn't answered yet).
 * - It *also* re-reads [ConsentInformation.canRequestAds] synchronously right away, so a returning
 *   user whose consent is already on disk gets ads without waiting for the network round-trip.
 * - [canRequestAds] is the single signal MainActivity watches to initialize MobileAds and start
 *   loading banners/interstitials; nothing ad-related happens while it's `false`.
 * - [privacyOptionsRequired] drives the Settings screen's "隱私選項" entry, which must exist (and
 *   only needs to exist) when UMP reports `PrivacyOptionsRequirementStatus.REQUIRED`.
 * - [isConsentFlowInProgress] lets InterstitialAdManager refuse to show over a consent / privacy
 *   options form.
 *
 * Note (docs/release.md 廣告決策): until a UMP consent message is published and verified in the
 * AdMob console, Play distribution excludes EEA/UK/CH — in those regions UMP would otherwise
 * report "form required" but have no form to show, and [canRequestAds] would stay `false`
 * (i.e. no ads, which is the safe failure mode).
 */
@Singleton
class AdsConsentManager @Inject constructor(
    @ApplicationContext context: Context
) {
    private val consentInformation: ConsentInformation =
        UserMessagingPlatform.getConsentInformation(context)

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    @Volatile
    var isConsentFlowInProgress: Boolean = false
        private set

    /** Must be called on the main thread with a live Activity (UMP shows its form on top of it). */
    fun gatherConsent(activity: Activity) {
        isConsentFlowInProgress = true
        consentInformation.requestConsentInfoUpdate(
            activity,
            buildRequestParameters(activity),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "Consent form error ${formError.errorCode}: ${formError.message}")
                    }
                    isConsentFlowInProgress = false
                    refreshState()
                }
            },
            { requestError ->
                // Typically offline. Fall back to whatever consent state is already stored (the
                // refreshState() below); no stored consent where it's required → no ads.
                Log.w(TAG, "Consent info update failed ${requestError.errorCode}: ${requestError.message}")
                isConsentFlowInProgress = false
                refreshState()
            }
        )
        // Returning users: consent from a previous session is usable immediately.
        refreshState()
    }

    /** Settings → "隱私選項": lets the user change/withdraw consent at any time. */
    fun showPrivacyOptionsForm(activity: Activity) {
        isConsentFlowInProgress = true
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            if (formError != null) {
                Log.w(TAG, "Privacy options form error ${formError.errorCode}: ${formError.message}")
            }
            isConsentFlowInProgress = false
            refreshState()
        }
    }

    private fun refreshState() {
        _canRequestAds.value = consentInformation.canRequestAds()
        _privacyOptionsRequired.value = consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    /**
     * Debug-only geography override (off by default; see `umpDebugGeography` in app/build.gradle.kts).
     * Release builds compile both BuildConfig fields as empty strings, so this always returns plain
     * parameters there.
     */
    private fun buildRequestParameters(activity: Activity): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder()
        val geography = when (BuildConfig.UMP_DEBUG_GEOGRAPHY.uppercase()) {
            "EEA" -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA
            "REGULATED_US_STATE" -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_REGULATED_US_STATE
            "OTHER" -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_OTHER
            else -> null
        }
        if (BuildConfig.DEBUG && geography != null) {
            val debugSettings = ConsentDebugSettings.Builder(activity)
                .setDebugGeography(geography)
                .apply {
                    if (BuildConfig.UMP_TEST_DEVICE_HASHED_ID.isNotEmpty()) {
                        addTestDeviceHashedId(BuildConfig.UMP_TEST_DEVICE_HASHED_ID)
                    }
                }
                .build()
            builder.setConsentDebugSettings(debugSettings)
        }
        return builder.build()
    }

    private companion object {
        const val TAG = "AdsConsent"
    }
}
