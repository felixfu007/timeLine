package com.timeline.onthisday.ui

import com.timeline.onthisday.data.settings.SortOrder

/**
 * Applies the user's chosen [SortOrder] to an already-fetched list of events (2026-07-30 user
 * request: "清單列表加入多種排序功能"). Pure/no-Compose-dependency on purpose so it's directly unit
 * testable on the JVM (see HistoryEventSortingTest).
 *
 * Sorts by [HistoryEventUiModel.year] as a signed [Int] comparison — not a `String`/lexicographic
 * comparison — so BCE years (negative, e.g. `-587`) order correctly relative to both other BCE
 * years and all CE years (`-587 < -30 < 238`), rather than a naive string-based sort which would
 * mis-order negative numbers (e.g. "-30" sorting before "-587" alphabetically). `sortedBy`/
 * `sortedByDescending` are stable sorts, so multiple events sharing the same [year] keep their
 * original relative order instead of being shuffled.
 *
 * 2026-12-02: events with no year are stored as the [UNKNOWN_YEAR] sentinel (0 — see
 * YearFormatting.kt), which a plain signed sort would wedge between the last BC and first AD
 * event. They're partitioned out and appended last in *both* orders instead: they have no place
 * on the timeline, and "unknown at the end" is what a reader expects whichever direction they
 * picked. [partition] preserves the input order within each half, so the stable-tie guarantee
 * above still holds (also among the unknown-year events themselves).
 */
fun List<HistoryEventUiModel>.sortedByOrder(order: SortOrder): List<HistoryEventUiModel> {
    val (known, unknown) = partition { isKnownYear(it.year) }
    val sortedKnown = when (order) {
        SortOrder.YEAR_ASCENDING -> known.sortedBy { it.year }
        SortOrder.YEAR_DESCENDING -> known.sortedByDescending { it.year }
    }
    return sortedKnown + unknown
}
