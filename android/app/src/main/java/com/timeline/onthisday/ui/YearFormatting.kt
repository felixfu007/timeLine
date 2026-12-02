package com.timeline.onthisday.ui

import com.timeline.onthisday.data.local.entity.UNKNOWN_YEAR
import java.util.Locale
import kotlin.math.abs

/**
 * `false` for the [UNKNOWN_YEAR] sentinel (0 — "the feed gave no year"; see its kdoc in
 * HistoryEventEntity.kt for why 0 is safe and why the column stays non-null); every other value,
 * negative = BC, is a real year. Everything that displays or sorts years goes through this file
 * ([formatYearLabel], [formatEventLine], [yearDigitsOrNull]) or HistoryEventSorting.kt
 * (unknown-last rule) so the sentinel is never printed as "【0】".
 */
fun isKnownYear(year: Int): Boolean = year != UNKNOWN_YEAR

/**
 * The localized format templates the year formatter needs, as raw (un-substituted) string
 * resources — see YearLabelResources.kt for the Context/Compose loaders. Passed in rather than
 * looked up here so [formatYearLabel]/[formatEventLine] stay pure Kotlin with no Android
 * dependency and are directly JVM-testable against the real `values/` and `values-en/` strings
 * (YearFormattingTest parses those XML files).
 *
 * @property shortAd `year_short_ad`: widget/list form for AD years, `%1$d` (e.g. "1969")
 * @property shortBc `year_short_bc`: widget/list form for BC years, zh `前%1$d` / en `%1$d BC`
 * @property longAd `detail_year_label`: detail-screen form for AD, zh `西元 %1$d 年` / en `Year %1$d`
 * @property longBc `detail_year_label_bc`: detail-screen form for BC, zh `西元前 %1$d 年` / en `%1$d BC`
 * @property eventLine `event_item_format`: `【%1$s】%2$s`, year label + event text (REQUIREMENTS.md
 *   2.2「【西元年份】事件標題」)
 */
data class YearLabelFormats(
    val shortAd: String,
    val shortBc: String,
    val longAd: String,
    val longBc: String,
    val eventLine: String
)

/** [SHORT] = the bracketed widget/list form; [LONG] = the detail screen's year line. */
enum class YearLabelStyle { SHORT, LONG }

/**
 * Formats a feed year for display (2026-12-02 fix: BC years used to render as "【-44】").
 *
 * The BC templates are filled with the *absolute* value: the feed's `-44` is "44 BC", not "-44
 * BC" — and, because there is no year 0, `-1` is "1 BC" (no off-by-one adjustment is needed when
 * just labelling; the "N 年前" arithmetic in docs/feature-backlog.md #3b is where the missing year
 * 0 matters). Substitution uses [Locale.ROOT] so digits are always ASCII — same as what
 * [buildYearHighlightedText] searches for when applying the Cinzel span.
 *
 * @return the label, or `null` for [UNKNOWN_YEAR] — callers omit the year entirely (no "【】",
 *   no detail year line) rather than printing a meaningless "0".
 */
fun formatYearLabel(year: Int, style: YearLabelStyle, formats: YearLabelFormats): String? {
    if (!isKnownYear(year)) return null
    val template = when (style) {
        YearLabelStyle.SHORT -> if (year > 0) formats.shortAd else formats.shortBc
        YearLabelStyle.LONG -> if (year > 0) formats.longAd else formats.longBc
    }
    return String.format(Locale.ROOT, template, abs(year))
}

/**
 * The single-line "【year】text" form shared by the in-app list row and the 4x1 widget. Unknown
 * year → just [text] (no empty "【】" bracket).
 */
fun formatEventLine(year: Int, text: String, formats: YearLabelFormats): String {
    val label = formatYearLabel(year, YearLabelStyle.SHORT, formats) ?: return text
    return String.format(Locale.ROOT, formats.eventLine, label, text)
}

/**
 * The digit run [buildYearHighlightedText] should style with Cinzel: the unsigned year as it
 * appears inside any of the [formatYearLabel] outputs (e.g. "44" in "【前44】" / "44 BC"), or
 * `null` for [UNKNOWN_YEAR] (nothing to highlight).
 */
fun yearDigitsOrNull(year: Int): String? = if (isKnownYear(year)) abs(year).toString() else null
