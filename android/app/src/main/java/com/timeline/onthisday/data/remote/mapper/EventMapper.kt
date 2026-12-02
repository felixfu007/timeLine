package com.timeline.onthisday.data.remote.mapper

import com.timeline.onthisday.data.local.entity.HistoryEventEntity
import com.timeline.onthisday.data.local.entity.UNKNOWN_YEAR
import com.timeline.onthisday.data.remote.dto.EventDto
import com.timeline.onthisday.data.remote.dto.PageDto
import com.timeline.onthisday.data.settings.AppLanguage

/**
 * Maps a Wikipedia API [EventDto] into the Room [HistoryEventEntity] used for local caching.
 *
 * M7 defect #1 fix: previously took a dedicated `EventLanguage` enum and wrote into whichever of
 * `textZh`/`textEn` matched, leaving the other column null (the "same event, two languages"
 * model — since disproven, see HistoryEventEntity's kdoc: zh.wikipedia.org and en.wikipedia.org's
 * On This Day feeds are independently curated event lists, not translations of each other). Now
 * takes the shared [AppLanguage] type (the same one driving both the UI display-language setting
 * and which Wikipedia feed was fetched) and always writes a single non-null
 * [HistoryEventEntity.text] tagged with [HistoryEventEntity.language]. Callers
 * (HistoryEventRepositoryImpl) are expected to have already filtered out entries with a null
 * `text` (F-01 #4 defensive parsing) before calling this, so `text.orEmpty()` here is a
 * last-resort safety net rather than the primary null-handling path.
 *
 * 2026-12-02 (API study, docs/feature-backlog.md 〈出乎意料的發現〉第 1、3 點):
 *  - the source page is now chosen by [pickPrimaryPage] (skips zh 「1988年」-style year articles)
 *    instead of `pages.firstOrNull()`;
 *  - a missing `year` is still stored as 0, now named [UNKNOWN_YEAR]:
 *    the feed has no year 0 (BC years are negative, -1 is 1 BC), so 0 is an unambiguous "no year"
 *    sentinel and the `year INTEGER NOT NULL` column — and so the Room schema/identity hash —
 *    stays unchanged (no migration; 0.10.x caches survive the update). Display/sort code treats
 *    it as unknown via YearFormatting.kt / HistoryEventSorting.kt.
 *
 * @param month 1..12, the month this event was requested/fetched for
 * @param day 1..31, the day this event was requested/fetched for
 * @param language which Wikipedia language edition [EventDto.text] was fetched from
 * @param cachedAt wall-clock time (epoch millis) this row is being written to the DB
 */
fun EventDto.toEntity(
    month: Int,
    day: Int,
    language: AppLanguage,
    cachedAt: Long
): HistoryEventEntity {
    val primaryPage = pickPrimaryPage(pages)
    val primaryPageUrl = primaryPage?.contentUrls?.desktop?.page ?: primaryPage?.contentUrls?.mobile?.page

    return HistoryEventEntity(
        month = month,
        day = day,
        year = year ?: UNKNOWN_YEAR,
        language = language.name,
        text = text.orEmpty(),
        categoryTag = null, // F-08 not implemented in Phase 1/2, see ANALYSIS.md 六、2
        sourceTitle = primaryPage?.title,
        sourceUrl = primaryPageUrl,
        sourceUpdatedAt = cachedAt,
        cachedAt = cachedAt
    )
}

/**
 * Picks the page to use as an event's "延伸閱讀"/source link (2026-12-02 API study,
 * docs/feature-backlog.md 〈出乎意料的發現〉第 1 點).
 *
 * Previously the mapper just took `pages.firstOrNull()`. In the zh feed the first related page is
 * almost always the *year* article — sampled 16/16 on zh `events/03/15` and 5/5 on zh
 * `selected/12/02` — so the detail screen's source link mostly opened 「1988年」/「前44年」 instead
 * of the event or person the text is about. en usually leads with the subject article but can
 * still list "44 BC"/"AD 79"-style year pages. Now: the first page whose title is *not* a
 * year/date/decade/century page ([isCalendarPageTitle]); if every page is one (or titles are
 * missing so nothing can be judged), fall back to the first page exactly as before, so an event
 * never loses its link because of this filter.
 *
 * Title-based rather than `type`/`description`-based on purpose: [PageDto] doesn't model those
 * fields, the feed's `type` can't tell them apart (year articles are ordinary articles), and `description` is
 * free-text that varies per wiki and is often absent — the title shape is the one signal that's
 * both present and stable in both feeds.
 *
 * Only affects rows written from now on: events already cached by 0.10.x keep their old year-page
 * link until the next successful fetch for that date/language replaces the rows (at most the
 * 35-day cache window), which is acceptable — the old link is a valid, just less useful, article.
 */
internal fun pickPrimaryPage(pages: List<PageDto>?): PageDto? {
    if (pages.isNullOrEmpty()) return null
    return pages.firstOrNull { page -> page.title?.let { !isCalendarPageTitle(it) } ?: false }
        ?: pages.first()
}

/**
 * `true` if [title] names a calendar page rather than an event/person/place article. Feed titles
 * use underscores for spaces ("44_BC", "March_15"), so both are accepted. Covers:
 *  - zh years / BC years / decades / centuries: 「1988年」「前44年」「公元前44年」「1980年代」「前1世紀」「20世纪」
 *  - zh dates: 「3月15日」
 *  - en years / eras / decades / centuries: "1988", "44 BC", "44 BCE", "AD 79", "79 AD",
 *    "1980s", "40s BC", "1st century BC", "20th century"
 *  - en dates: "March 15"
 * Anchored on both ends, so titles that merely *start* with a year (「1911年辛亥革命」, "1917 (2019
 * film)", "2008 Summer Olympics") are kept as real articles.
 */
internal fun isCalendarPageTitle(title: String): Boolean {
    val normalized = title.trim().replace('_', ' ')
    return CALENDAR_TITLE_PATTERNS.any { it.matches(normalized) }
}

private val CALENDAR_TITLE_PATTERNS: List<Regex> = listOf(
    // zh: optional 公元/西元 + optional 前 + digits + 年 / 年代; centuries 世紀/世纪
    Regex("""^(?:公元|西元)?前?\d{1,4}年(?:代)?$"""),
    Regex("""^(?:公元|西元)?前?\d{1,2}世[紀纪]$"""),
    Regex("""^\d{1,2}月\d{1,2}日$"""),
    // en: bare year, era-suffixed/prefixed year, decade, century
    Regex("""^\d{1,4}$"""),
    Regex("""^\d{1,4} (?:BC|BCE|AD|CE)$"""),
    Regex("""^(?:AD|CE) \d{1,4}$"""),
    Regex("""^\d{1,4}0s(?: (?:BC|BCE))?$"""),
    Regex("""^\d{1,2}(?:st|nd|rd|th) (?:century|millennium)(?: (?:BC|BCE))?$""", RegexOption.IGNORE_CASE),
    Regex(
        """^(?:January|February|March|April|May|June|July|August|September|October|November|December) \d{1,2}$"""
    )
)
