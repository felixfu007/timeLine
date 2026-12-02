package com.timeline.onthisday.ads

import com.timeline.onthisday.BuildConfig

/**
 * AdMob ad unit IDs for the current build type. The values themselves live in exactly one place —
 * the "AdMob IDs" block at the top of `app/build.gradle.kts` — and reach code via BuildConfig
 * (the App ID goes to the manifest via a manifestPlaceholder instead, since the SDK reads it from
 * there). Debug = Google's official test IDs; release = the real IDs (the build refuses to package
 * a release while they're still placeholders, unless `-PallowTestAdIdsInRelease=true`).
 */
object AdUnitIds {
    const val BANNER: String = BuildConfig.ADMOB_BANNER_AD_UNIT_ID
    const val INTERSTITIAL: String = BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID
}
