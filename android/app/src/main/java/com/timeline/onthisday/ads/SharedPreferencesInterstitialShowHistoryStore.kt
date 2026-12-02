package com.timeline.onthisday.ads

import android.content.Context
import androidx.core.content.edit

/**
 * [InterstitialShowHistoryStore] backed by a tiny private SharedPreferences file — one long. Not
 * the app's DataStore (data/settings/): that holds user-facing settings and is read through
 * suspend APIs, while this is an ads-internal value read synchronously on the rare
 * "3rd return in a fresh process" path. SharedPreferences loads the file on a background thread
 * at construction and `apply()` writes asynchronously, so neither side blocks the UI noticeably.
 * `allowBackup="false"` keeps it off backups, so a reinstall starts clean (matching the reset
 * firstInstallTime).
 */
class SharedPreferencesInterstitialShowHistoryStore(context: Context) : InterstitialShowHistoryStore {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun lastShownWallClockMillis(): Long? =
        if (prefs.contains(KEY_LAST_SHOWN)) prefs.getLong(KEY_LAST_SHOWN, 0L) else null

    override fun setLastShownWallClockMillis(millis: Long) {
        prefs.edit { putLong(KEY_LAST_SHOWN, millis) }
    }

    private companion object {
        const val PREFS_NAME = "ads_interstitial"
        const val KEY_LAST_SHOWN = "last_shown_wall_clock_ms"
    }
}
