package com.timeline.onthisday.ui

import com.timeline.onthisday.data.local.entity.UNKNOWN_YEAR
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * 2026-12-02 — BC years used to render as "【-44】" and year-less events as "【0】". Pure JVM tests
 * for YearFormatting.kt, run against the *real* templates: [YearLabelFormats] is built by parsing
 * `src/main/res/values/strings.xml` (zh-TW, the default locale) and `values-en/strings.xml`
 * directly, so a resource edit that breaks the expected output (e.g. dropping 「前」, or reverting
 * `event_item_format` to `%1$d`) fails here instead of only on a device.
 */
class YearFormattingTest {

    private val zh = loadFormats("values")
    private val en = loadFormats("values-en")

    // --- AD: output unchanged from before the fix ---

    @Test
    fun ad_zh() {
        assertEquals("1969", formatYearLabel(1969, YearLabelStyle.SHORT, zh))
        assertEquals("西元 1969 年", formatYearLabel(1969, YearLabelStyle.LONG, zh))
        assertEquals("【1969】登月", formatEventLine(1969, "登月", zh))
    }

    @Test
    fun ad_en() {
        assertEquals("1969", formatYearLabel(1969, YearLabelStyle.SHORT, en))
        assertEquals("Year 1969", formatYearLabel(1969, YearLabelStyle.LONG, en))
        assertEquals("【1969】Moon landing", formatEventLine(1969, "Moon landing", en))
    }

    @Test
    fun ad_yearOne_isNotTreatedAsUnknown() {
        assertEquals("【1】x", formatEventLine(1, "x", zh))
        assertEquals("西元 1 年", formatYearLabel(1, YearLabelStyle.LONG, zh))
    }

    // --- BC: negative feed years, absolute value + localized marker, never a minus sign ---

    @Test
    fun bc_zh() {
        assertEquals("前44", formatYearLabel(-44, YearLabelStyle.SHORT, zh))
        assertEquals("西元前 44 年", formatYearLabel(-44, YearLabelStyle.LONG, zh))
        assertEquals("【前44】凱撒遇刺", formatEventLine(-44, "凱撒遇刺", zh))
    }

    @Test
    fun bc_en() {
        assertEquals("44 BC", formatYearLabel(-44, YearLabelStyle.SHORT, en))
        assertEquals("44 BC", formatYearLabel(-44, YearLabelStyle.LONG, en))
        assertEquals("【44 BC】Julius Caesar is assassinated", formatEventLine(-44, "Julius Caesar is assassinated", en))
    }

    @Test
    fun bc_minusOne_isOneBc_noYearZeroOffByOne() {
        assertEquals("【前1】x", formatEventLine(-1, "x", zh))
        assertEquals("西元前 1 年", formatYearLabel(-1, YearLabelStyle.LONG, zh))
        assertEquals("【1 BC】x", formatEventLine(-1, "x", en))
        assertEquals("1 BC", formatYearLabel(-1, YearLabelStyle.LONG, en))
    }

    @Test
    fun bc_neverContainsMinusSign() {
        for (formats in listOf(zh, en)) {
            for (year in listOf(-1, -44, -474, -2000)) {
                for (style in YearLabelStyle.entries) {
                    assertFalse(formatYearLabel(year, style, formats)!!.contains('-'))
                }
            }
        }
    }

    // --- Unknown year (0 sentinel): no label, no brackets ---

    @Test
    fun unknownYear_hasNoLabelInEitherLocaleOrStyle() {
        assertFalse(isKnownYear(UNKNOWN_YEAR))
        for (formats in listOf(zh, en)) {
            assertNull(formatYearLabel(UNKNOWN_YEAR, YearLabelStyle.SHORT, formats))
            assertNull(formatYearLabel(UNKNOWN_YEAR, YearLabelStyle.LONG, formats))
        }
    }

    @Test
    fun unknownYear_eventLineIsJustTheText() {
        assertEquals("某個沒有年份的事件", formatEventLine(UNKNOWN_YEAR, "某個沒有年份的事件", zh))
        assertEquals("An undated event", formatEventLine(UNKNOWN_YEAR, "An undated event", en))
    }

    @Test
    fun isKnownYear_trueForAdAndBc() {
        assertTrue(isKnownYear(1969))
        assertTrue(isKnownYear(-44))
        assertTrue(isKnownYear(-1))
    }

    // --- Cinzel highlight digits ---

    @Test
    fun yearDigits_areUnsignedSoTheyAppearInsideBcLabels() {
        assertEquals("1969", yearDigitsOrNull(1969))
        assertEquals("44", yearDigitsOrNull(-44))
        assertNull(yearDigitsOrNull(UNKNOWN_YEAR))
        for (formats in listOf(zh, en)) {
            for (style in YearLabelStyle.entries) {
                assertTrue(formatYearLabel(-44, style, formats)!!.contains(yearDigitsOrNull(-44)!!))
            }
        }
    }

    @Test
    fun eventTextContainingPercentSigns_isNotReinterpretedAsAFormat() {
        // The event text is passed as a %2$s *argument*, never as the template, so a literal "%"
        // in Wikipedia text (e.g. "50%") must come through unchanged.
        assertEquals("【1969】50% d", formatEventLine(1969, "50% d", zh))
    }

    private fun loadFormats(valuesDir: String): YearLabelFormats {
        val strings = readStrings(valuesDir)
        return YearLabelFormats(
            shortAd = strings.getValue("year_short_ad"),
            shortBc = strings.getValue("year_short_bc"),
            longAd = strings.getValue("detail_year_label"),
            longBc = strings.getValue("detail_year_label_bc"),
            eventLine = strings.getValue("event_item_format")
        )
    }

    /** Gradle runs unit tests with the module (`app/`) as working dir; also tolerate the root. */
    private fun readStrings(valuesDir: String): Map<String, String> {
        val file = listOf("src/main/res/$valuesDir/strings.xml", "app/src/main/res/$valuesDir/strings.xml")
            .map(::File)
            .first { it.isFile }
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            .getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val element = nodes.item(i) as Element
            element.getAttribute("name") to element.textContent
        }
    }
}
