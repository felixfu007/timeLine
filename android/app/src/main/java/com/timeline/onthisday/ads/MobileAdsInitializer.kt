package com.timeline.onthisday.ads

import android.content.Context
import com.google.android.gms.ads.MobileAds
import com.timeline.onthisday.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Initializes the Google Mobile Ads SDK at most once per process, off the main thread (Google's
 * recommendation — `MobileAds.initialize` does disk/WebView work that would otherwise jank the
 * first frames).
 *
 * Only ever called *after* [AdsConsentManager.canRequestAds] turned `true` (see MainActivity): the
 * SDK must not start requesting anything before UMP says it may. Not started from
 * TimelineApplication either, because that also runs for Widget / WorkManager-only process starts,
 * where no ad can ever be shown.
 *
 * [isReady] flips to `true` in the initialization-complete callback; banners and the interstitial
 * preload wait for it. The scope is process-lifetime on purpose (this is a @Singleton) — a
 * screen-scoped scope could be cancelled mid-initialization by an Activity recreate (e.g. a
 * language change).
 */
@Singleton
class MobileAdsInitializer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @IoDispatcher ioDispatcher: CoroutineDispatcher
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val started = AtomicBoolean(false)

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    fun initializeOnce() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            MobileAds.initialize(context) { _isReady.value = true }
        }
    }
}
