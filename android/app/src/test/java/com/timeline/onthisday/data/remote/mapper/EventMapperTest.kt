package com.timeline.onthisday.data.remote.mapper

import com.timeline.onthisday.data.local.entity.UNKNOWN_YEAR
import com.timeline.onthisday.data.remote.dto.ContentUrlsDto
import com.timeline.onthisday.data.remote.dto.EventDto
import com.timeline.onthisday.data.remote.dto.PageDto
import com.timeline.onthisday.data.remote.dto.PageUrlDto
import com.timeline.onthisday.data.settings.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit test for the DTO -> Entity mapping (no Android framework / emulator needed).
 *
 * M7 defect #1 fix: `toEntity()` now takes the shared [AppLanguage] type (rather than a
 * dedicated `EventLanguage` enum) and writes a single [entity.text]/[entity.language] pair
 * instead of filling one of two `textZh`/`textEn` columns — see EventMapper.kt's kdoc and
 * HistoryEventEntity's kdoc for why the old "same event in two languages" model was replaced.
 */
class EventMapperTest {

    @Test
    fun zhEventMapsTextAndTagsItWithZhHantLanguage() {
        val dto = EventDto(year = 1969, text = "阿波羅11號太空人阿姆斯壯成為首位登陸月球的人類", pages = null)

        val entity = dto.toEntity(month = 7, day = 20, language = AppLanguage.ZH_HANT, cachedAt = 1_000L)

        assertEquals(7, entity.month)
        assertEquals(20, entity.day)
        assertEquals(1969, entity.year)
        assertEquals(AppLanguage.ZH_HANT.name, entity.language)
        assertEquals("阿波羅11號太空人阿姆斯壯成為首位登陸月球的人類", entity.text)
        assertEquals(1_000L, entity.cachedAt)
        assertEquals(1_000L, entity.sourceUpdatedAt)
        assertNull(entity.categoryTag)
    }

    @Test
    fun enEventMapsTextAndTagsItWithEnLanguage() {
        val dto = EventDto(year = 1969, text = "Apollo 11 astronaut Neil Armstrong becomes the first human to walk on the Moon.")

        val entity = dto.toEntity(month = 7, day = 20, language = AppLanguage.EN, cachedAt = 2_000L)

        assertEquals(AppLanguage.EN.name, entity.language)
        assertEquals("Apollo 11 astronaut Neil Armstrong becomes the first human to walk on the Moon.", entity.text)
    }

    @Test
    fun missingYearIsStoredAsTheUnknownYearSentinelRatherThanThrowing() {
        val dto = EventDto(year = null, text = "Some event with no year field")

        val entity = dto.toEntity(month = 2, day = 29, language = AppLanguage.ZH_HANT, cachedAt = 3_000L)

        assertEquals(UNKNOWN_YEAR, entity.year)
        assertEquals(0, entity.year) // the sentinel value itself is part of the (unchanged) cache contract
    }

    @Test
    fun missingTextDefaultsToEmptyStringRatherThanThrowing() {
        // Callers (HistoryEventRepositoryImpl) are expected to filter out null-text entries
        // before calling toEntity(), but this is a defensive last-resort, not the primary path.
        val dto = EventDto(year = 1969, text = null)

        val entity = dto.toEntity(month = 7, day = 20, language = AppLanguage.ZH_HANT, cachedAt = 3_500L)

        assertEquals("", entity.text)
    }

    @Test
    fun eventWithPagesMapsSourceTitleAndPrefersDesktopUrl() {
        val dto = EventDto(
            year = 1969,
            text = "阿波羅11號太空人阿姆斯壯成為首位登陸月球的人類",
            pages = listOf(
                PageDto(
                    title = "阿波羅11號",
                    extract = "阿波羅11號是美國太空總署阿波羅計劃的第五次載人任務……",
                    contentUrls = ContentUrlsDto(
                        desktop = PageUrlDto(page = "https://zh.wikipedia.org/wiki/阿波羅11號"),
                        mobile = PageUrlDto(page = "https://zh.m.wikipedia.org/wiki/阿波羅11號")
                    )
                )
            )
        )

        val entity = dto.toEntity(month = 7, day = 20, language = AppLanguage.ZH_HANT, cachedAt = 4_000L)

        assertEquals("阿波羅11號", entity.sourceTitle)
        assertEquals("https://zh.wikipedia.org/wiki/阿波羅11號", entity.sourceUrl)
    }

    @Test
    fun eventWithoutPagesLeavesSourceFieldsNull() {
        val dto = EventDto(year = 1969, text = "Some event", pages = null)

        val entity = dto.toEntity(month = 7, day = 20, language = AppLanguage.ZH_HANT, cachedAt = 5_000L)

        assertNull(entity.sourceTitle)
        assertNull(entity.sourceUrl)
    }

    // --- 2026-12-02: primary ("延伸閱讀") page skips year/date pages ---

    private fun page(title: String?, url: String? = title?.let { "https://example.org/wiki/$it" }) =
        PageDto(title = title, contentUrls = url?.let { ContentUrlsDto(desktop = PageUrlDto(page = it)) })

    @Test
    fun zhYearPageFirst_picksTheEventArticle() {
        // Shape of zh events/03/15 (-44): year article first, subject article after.
        val dto = EventDto(
            year = -44,
            text = "羅馬共和國獨裁官凱撒遇刺身亡",
            pages = listOf(page("前44年"), page("尤利烏斯·凱撒"), page("羅馬共和國"))
        )

        val entity = dto.toEntity(month = 3, day = 15, language = AppLanguage.ZH_HANT, cachedAt = 6_000L)

        assertEquals("尤利烏斯·凱撒", entity.sourceTitle)
        assertEquals("https://example.org/wiki/尤利烏斯·凱撒", entity.sourceUrl)
    }

    @Test
    fun zhAdYearPageFirst_picksTheEventArticle() {
        val pages = listOf(page("1988年"), page("貝娜齊爾·布托"))

        assertEquals("貝娜齊爾·布托", pickPrimaryPage(pages)?.title)
    }

    @Test
    fun enYearPageFirst_picksTheEventArticle_underscoreTitles() {
        assertEquals("Assassination_of_Julius_Caesar", pickPrimaryPage(listOf(page("44_BC"), page("Assassination_of_Julius_Caesar")))?.title)
        assertEquals("Mount_Vesuvius", pickPrimaryPage(listOf(page("AD_79"), page("Mount_Vesuvius")))?.title)
        assertEquals("Apollo_11", pickPrimaryPage(listOf(page("1969"), page("Apollo_11")))?.title)
    }

    @Test
    fun enSubjectArticleFirst_isKeptAsBefore() {
        val pages = listOf(page("Battle_of_Austerlitz"), page("1805"))

        assertEquals("Battle_of_Austerlitz", pickPrimaryPage(pages)?.title)
    }

    @Test
    fun allYearPages_fallsBackToTheFirstPage() {
        val pages = listOf(page("前44年"), page("3月15日"))

        assertSame(pages.first(), pickPrimaryPage(pages))
    }

    @Test
    fun nullOrEmptyPages_giveNoPrimaryPage() {
        assertNull(pickPrimaryPage(null))
        assertNull(pickPrimaryPage(emptyList()))
        val entity = EventDto(year = 1969, text = "x", pages = emptyList())
            .toEntity(month = 7, day = 20, language = AppLanguage.EN, cachedAt = 7_000L)
        assertNull(entity.sourceTitle)
        assertNull(entity.sourceUrl)
    }

    @Test
    fun pagesWithoutTitles_areSkippedButStillUsableAsFallback() {
        val untitled = page(title = null, url = "https://example.org/untitled")
        assertEquals("尤利烏斯·凱撒", pickPrimaryPage(listOf(untitled, page("前44年"), page("尤利烏斯·凱撒")))?.title)
        assertSame(untitled, pickPrimaryPage(listOf(untitled)))
    }

    @Test
    fun calendarTitleDetection() {
        listOf(
            "1988年", "前44年", "公元前44年", "西元前44年", "1980年代", "前1世紀", "20世纪", "3月15日",
            "1988", "44 BC", "44_BCE", "AD 79", "79_AD", "1980s", "40s_BC", "1st_century_BC",
            "20th century", "March_15", "December 2"
        ).forEach { assertTrue("expected calendar page: $it", isCalendarPageTitle(it)) }

        listOf(
            "尤利烏斯·凱撒", "1911年辛亥革命", "二二八事件", "阿波羅11號",
            "Apollo_11", "1917_(2019_film)", "2008_Summer_Olympics", "Nineteen_Eighty-Four",
            "Ides_of_March", "March_on_Rome"
        ).forEach { assertFalse("expected subject article: $it", isCalendarPageTitle(it)) }
    }
}
