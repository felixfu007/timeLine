package com.timeline.onthisday.di

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import com.timeline.onthisday.BuildConfig
import com.timeline.onthisday.ads.InterstitialFrequencyPolicy
import com.timeline.onthisday.ads.MonotonicClock
import com.timeline.onthisday.ads.SharedPreferencesInterstitialShowHistoryStore
import com.timeline.onthisday.ads.WallClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AdsModule {

    @Provides
    fun provideMonotonicClock(): MonotonicClock = MonotonicClock { SystemClock.elapsedRealtime() }

    @Provides
    fun provideWallClock(): WallClock = WallClock { System.currentTimeMillis() }

    /**
     * Singleton so the per-session counters and the in-process "last shown" time are shared
     * process-wide (ProcessLifecycleOwner's ON_START in TimelineApplication and the NavHost's
     * Detail → List listener must hit the same instance).
     *
     * `firstInstallTime` is read once here: it can't change while this process is alive (a
     * reinstall kills the process). If the lookup somehow fails, "now" is used, i.e. the
     * 24 h install grace starts from this process — the conservative (ad-free) direction.
     */
    @Provides
    @Singleton
    fun provideInterstitialFrequencyPolicy(
        @ApplicationContext context: Context,
        monotonicClock: MonotonicClock,
        wallClock: WallClock
    ): InterstitialFrequencyPolicy =
        InterstitialFrequencyPolicy(
            monotonicClock = monotonicClock,
            wallClock = wallClock,
            firstInstallWallClockMillis = firstInstallTime(context) ?: wallClock.nowMillis(),
            historyStore = SharedPreferencesInterstitialShowHistoryStore(context),
            // 24 h, except in QA builds built with -PinterstitialInstallGraceMinutes (debug, or
            // release + allowTestAdIdsInRelease only — see app/build.gradle.kts).
            installGraceMillis = BuildConfig.INTERSTITIAL_INSTALL_GRACE_MILLIS
        )

    private fun firstInstallTime(context: Context): Long? =
        try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            info.firstInstallTime
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
}
