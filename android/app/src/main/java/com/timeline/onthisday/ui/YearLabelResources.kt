package com.timeline.onthisday.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.timeline.onthisday.R

/**
 * Loads [YearLabelFormats] from string resources for a plain [Context] — used by the widget,
 * which must pass a Context already overridden to the user's chosen [com.timeline.onthisday.data.settings.AppLanguage]'s locale (see
 * HistoryWidget.withAppLocale: the widget process doesn't get AppCompat's per-app locale).
 * `getString(id)` with no format args returns the raw template ("%1$d" intact), which is exactly
 * what the pure formatter in YearFormatting.kt substitutes into.
 */
fun Context.yearLabelFormats(): YearLabelFormats = YearLabelFormats(
    shortAd = getString(R.string.year_short_ad),
    shortBc = getString(R.string.year_short_bc),
    longAd = getString(R.string.detail_year_label),
    longBc = getString(R.string.detail_year_label_bc),
    eventLine = getString(R.string.event_item_format)
)

/**
 * Compose counterpart of [Context.yearLabelFormats] for the in-app screens. Uses [stringResource]
 * so it follows the Activity's AppCompat per-app locale and re-reads on configuration change,
 * like every other string on those screens.
 */
@Composable
fun yearLabelFormats(): YearLabelFormats = YearLabelFormats(
    shortAd = stringResource(R.string.year_short_ad),
    shortBc = stringResource(R.string.year_short_bc),
    longAd = stringResource(R.string.detail_year_label),
    longBc = stringResource(R.string.detail_year_label_bc),
    eventLine = stringResource(R.string.event_item_format)
)
