package com.timeline.onthisday.ads

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Route-sequence logic of the interstitial trigger. The NavController behaviour these sequences
 * model (navigate-with-popUpTo dispatches only its final destination; back from the only entry
 * finishes the Activity without a destination change) is framework behaviour verified on device
 * (QA_PLAN_0.10.0.md 5.7 / H4), not here.
 */
class DetailToListReturnDetectorTest {

    private val detector = DetailToListReturnDetector(detailRoute = DETAIL, listRoute = LIST)

    private fun feed(vararg routes: String?): List<Boolean> = routes.map { detector.onDestinationChanged(it) }

    @Test
    fun inAppBackFromDetailIsAReturn() {
        assertEquals(listOf(false, false, true), feed(LIST, DETAIL, LIST))
    }

    @Test
    fun widgetTapFromDetailAToDetailBIsNotAReturn() {
        // H4: on Detail A, Widget tap → navigate(Detail B) { popUpTo(List) } dispatches Detail B only.
        assertEquals(listOf(false, false, false), feed(LIST, DETAIL, DETAIL))
    }

    @Test
    fun widgetColdStartThenBackCountsOnce() {
        // Cold start from the Widget: List (start destination) → Detail pushed → back to List.
        assertEquals(listOf(false, false, true), feed(LIST, DETAIL, LIST))
    }

    @Test
    fun settingsToListIsNotAReturn() {
        assertEquals(listOf(false, false, false), feed(LIST, SETTINGS, LIST))
    }

    @Test
    fun freshDetectorLandingOnListIsNotAReturn() {
        // Activity recreate (language change) → new NavController + detector, first route List.
        assertEquals(listOf(false), feed(LIST))
    }

    @Test
    fun widgetTapFromSettingsIntoDetailThenBackIsAReturn() {
        assertEquals(listOf(false, false, false, true), feed(LIST, SETTINGS, DETAIL, LIST))
    }

    @Test
    fun nullRouteBreaksTheSequence() {
        assertEquals(listOf(false, false, false), feed(DETAIL, null, LIST))
    }

    private companion object {
        const val LIST = "list"
        const val DETAIL = "detail/{eventId}"
        const val SETTINGS = "settings"
    }
}
