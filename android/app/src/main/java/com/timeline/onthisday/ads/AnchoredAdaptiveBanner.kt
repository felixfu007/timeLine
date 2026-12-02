package com.timeline.onthisday.ads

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
 * Sizing: `AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize` with the available width in
 * dp. (Google's banner guide, read 2026-12-02, now shows `getLargeAnchoredAdaptiveBannerAdSize`,
 * but that API only exists in play-services-ads 25.x, which this project can't use yet — see the
 * pin note in gradle/libs.versions.toml. Switch to it when upgrading.) A width change (rotation, split screen, foldable) re-keys and creates a fresh, correctly sized
 * AdView; the old one is destroyed.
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

@Composable
private fun BannerAdView(adUnitId: String, widthDp: Int) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLoaded by remember { mutableStateOf(false) }

    val adView = remember {
        AdView(context).apply {
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
            this.adUnitId = adUnitId
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    isLoaded = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.d(TAG, "Banner failed to load (${error.code}): ${error.message}")
                    isLoaded = false
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(adView, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> adView.resume()
                Lifecycle.Event.ON_PAUSE -> adView.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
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
