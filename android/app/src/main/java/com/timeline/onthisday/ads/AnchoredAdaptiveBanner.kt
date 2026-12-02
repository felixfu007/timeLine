package com.timeline.onthisday.ads

import android.net.ConnectivityManager
import android.net.Network
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * Anchored adaptive banner for a screen's `Scaffold(bottomBar = …)` slot (list + detail screens
 * only; never the Widget, never Settings). Only compose this once ads may be requested *and* the
 * SDK is initialized — MainActivity's NavHost gates it on exactly that.
 *
 * Layout rules:
 * - **Collapses to zero height until an ad has actually loaded** (and again if a refresh fails),
 *   so no-fill / offline / errors never leave a blank gap. While collapsed it also contributes no
 *   bottom inset of its own, so Scaffold falls back to its normal `contentWindowInsets` handling —
 *   i.e. the screen looks exactly like it did before ads existed.
 * - Once loaded, it sits *above* the system navigation bar (a nav-bar-height spacer below it):
 *   Scaffold's bottomBar slot doesn't pad for insets by itself (Material's own bottom bars do it
 *   internally), and under targetSdk 36's enforced edge-to-edge the ad would otherwise slide under
 *   the gesture/3-button bar. Scaffold then pads the content by this whole bar's height, so the ad
 *   never covers list rows / detail text.
 * - Horizontal safe-drawing insets (landscape nav bar, display cutouts) are *always* applied, even
 *   while collapsed, so the width the ad size is computed from doesn't change at the moment the
 *   ad loads (which would otherwise re-key and reload the AdView in a loop).
 *
 * Sizing: `AdSize.getLargeAnchoredAdaptiveBannerAdSize` (current orientation) with the available
 * width in dp — what Google's banner guide shows since 25.x, where the old
 * `getCurrentOrientation`/`Portrait`/`Landscape`-`AnchoredAdaptiveBannerAdSize` trio is deprecated.
 * A "large" anchored banner may be *taller* than the old size for the same width (the SDK picks the
 * height); nothing here assumes a fixed height — the AdView wraps its content and Scaffold pads the
 * screen by whatever the bottom bar measures. A width change (rotation, split screen, foldable)
 * re-keys and creates a fresh, correctly sized AdView; the old one is destroyed.
 *
 * Lifecycle: the AdView is paused/resumed with the hosting lifecycle (stops refresh + WebView work
 * in the background) and destroyed when it leaves composition (navigation away, Activity recreate).
 */
@Composable
fun AnchoredAdaptiveBanner(adUnitId: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    ) {
        val widthDp = maxWidth.value.toInt()
        if (widthDp > 0) {
            key(widthDp, adUnitId) {
                BannerAdView(adUnitId = adUnitId, widthDp = widthDp)
            }
        }
    }
}

/**
 * Retry after a failed load (QA H3 — previously a banner that failed offline stayed collapsed
 * until the screen was recomposed). The SDK auto-refreshes a banner that *has* loaded, but never
 * retries one whose load failed, so this does, triggered by two events only — no polling timer:
 * - the default network becoming available (ConnectivityManager callback, registered only while
 *   this AdView is in composition *and* the host is at least STARTED, so nothing runs in the
 *   background); `onAvailable` fires once per network switch, not continuously;
 * - the host resuming (user came back to the app — covers no-fill and other non-network errors).
 * Each is gated on "last load failed, none in flight" and at most one attempt per
 * [MIN_RETRY_INTERVAL_MILLIS], so flapping connectivity or rapid resume/pause can't turn into a
 * request loop. A trigger that arrives inside that window (typical: offline load fails, network
 * returns a few seconds later) isn't dropped but deferred to the end of the window — at most one
 * such deferred retry is pending at a time, and it re-checks the gates (and that the AdView still
 * exists and the host is still STARTED — never a request from the background) when it runs. If
 * that retry fails too, nothing more happens until the next trigger.
 * `ACCESS_NETWORK_STATE` is merged in by play-services-ads (AndroidManifest.xml comment).
 * Main-thread only.
 */
private class BannerRetryState {
    var isLoading = false
    var lastLoadFailed = false
    var isDisposed = false
    var isHostStarted = false
    private var lastAttemptAtMillis = 0L
    private var deferredRetryPending = false

    fun load(adView: AdView) {
        isLoading = true
        lastLoadFailed = false
        lastAttemptAtMillis = SystemClock.elapsedRealtime()
        adView.loadAd(AdRequest.Builder().build())
    }

    fun retryIfNeeded(adView: AdView) {
        if (isDisposed || !isHostStarted || !lastLoadFailed || isLoading) return
        val sinceLastAttempt = SystemClock.elapsedRealtime() - lastAttemptAtMillis
        if (sinceLastAttempt < MIN_RETRY_INTERVAL_MILLIS) {
            if (!deferredRetryPending) {
                deferredRetryPending = true
                adView.postDelayed({
                    deferredRetryPending = false
                    retryIfNeeded(adView)
                }, MIN_RETRY_INTERVAL_MILLIS - sinceLastAttempt)
            }
            return
        }
        Log.d(TAG, "Retrying banner load")
        load(adView)
    }
}

@Composable
private fun BannerAdView(adUnitId: String, widthDp: Int) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLoaded by remember { mutableStateOf(false) }
    val retryState = remember { BannerRetryState() }

    val adView = remember {
        AdView(context).apply {
            setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp))
            this.adUnitId = adUnitId
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    isLoaded = true
                    retryState.isLoading = false
                    retryState.lastLoadFailed = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.d(TAG, "Banner failed to load (${error.code}): ${error.message}")
                    isLoaded = false
                    retryState.isLoading = false
                    retryState.lastLoadFailed = true
                }
            }
            retryState.load(this)
        }
    }

    DisposableEffect(adView, lifecycleOwner) {
        val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                // Called on ConnectivityThread; AdView must be driven from the main thread.
                adView.post { retryState.retryIfNeeded(adView) }
            }
        }
        var networkCallbackRegistered = false
        fun registerNetworkCallback() {
            if (networkCallbackRegistered || connectivityManager == null) return
            networkCallbackRegistered = runCatching {
                connectivityManager.registerDefaultNetworkCallback(networkCallback)
            }.isSuccess
        }
        fun unregisterNetworkCallback() {
            if (!networkCallbackRegistered) return
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
            networkCallbackRegistered = false
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    retryState.isHostStarted = true
                    registerNetworkCallback()
                }
                Lifecycle.Event.ON_RESUME -> {
                    adView.resume()
                    retryState.retryIfNeeded(adView)
                }
                Lifecycle.Event.ON_PAUSE -> adView.pause()
                Lifecycle.Event.ON_STOP -> {
                    retryState.isHostStarted = false
                    unregisterNetworkCallback()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterNetworkCallback()
            retryState.isDisposed = true
            adView.destroy()
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        AndroidView(
            factory = { adView },
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isLoaded) Modifier.wrapContentHeight() else Modifier.height(0.dp))
        )
        if (isLoaded) {
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

private const val TAG = "BannerAds"

/** Floor between two banner load attempts triggered by [BannerRetryState]. */
private const val MIN_RETRY_INTERVAL_MILLIS: Long = 30_000L
