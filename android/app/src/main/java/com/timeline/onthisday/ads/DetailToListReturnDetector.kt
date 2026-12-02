package com.timeline.onthisday.ads

/**
 * Decides, from the sequence of NavController destination routes, which changes are an in-app
 * "Detail → List" return — the only interstitial trigger (wired in MainActivity's NavHost via
 * `OnDestinationChangedListener`, so the TopAppBar "←", system back and predictive back are all
 * covered identically). Extracted from the composable so the route logic is JVM-unit-testable
 * (DetailToListReturnDetectorTest).
 *
 * QA H4: a Widget tap while on Detail A runs `navigate(Detail B) { popUpTo(List) }`. Navigation
 * dispatches only the *final* destination of a navigate-with-popUpTo, so the listener sees
 * Detail → Detail, never Detail → List, and neither a return is counted nor an interstitial
 * shown. Back from a Detail that is the only entry finishes the Activity (no destination change),
 * so "back exits the app" can never trigger it either. A fresh instance per NavController (i.e.
 * per Activity instance) starts with no previous route, so an Activity recreate landing on List
 * isn't mistaken for a return.
 */
class DetailToListReturnDetector(
    private val detailRoute: String,
    private val listRoute: String
) {
    private var previousRoute: String? = null

    /** @return `true` if this change is a Detail → List return. */
    fun onDestinationChanged(route: String?): Boolean {
        val isReturn = previousRoute == detailRoute && route == listRoute
        previousRoute = route
        return isReturn
    }
}
