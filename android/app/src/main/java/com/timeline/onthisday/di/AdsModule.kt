package com.timeline.onthisday.di

import android.os.Process
import android.os.SystemClock
import com.timeline.onthisday.ads.InterstitialFrequencyPolicy
import com.timeline.onthisday.ads.MonotonicClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AdsModule {

    @Provides
    fun provideMonotonicClock(): MonotonicClock = MonotonicClock { SystemClock.elapsedRealtime() }

    /**
     * Singleton so the "last shown" timestamp is shared process-wide. `Process.getStartElapsedRealtime()`
     * (API 24+, minSdk is 26) is on the same timebase as [SystemClock.elapsedRealtime], giving the
     * policy the real process start rather than its own (lazy) construction time.
     */
    @Provides
    @Singleton
    fun provideInterstitialFrequencyPolicy(clock: MonotonicClock): InterstitialFrequencyPolicy =
        InterstitialFrequencyPolicy(clock = clock, processStartMillis = Process.getStartElapsedRealtime())
}
