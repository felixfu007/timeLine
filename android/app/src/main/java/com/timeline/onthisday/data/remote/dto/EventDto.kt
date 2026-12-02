package com.timeline.onthisday.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * One "歷史上的今天" event, per REQUIREMENTS.md 第七章 response example:
 * { "year": 1969, "text": "...", "pages": [ { "title": "...", "extract": "..." } ] }
 *
 * `@param:Json` (all DTOs in this package): explicit use-site target = exactly where Kotlin < 2.2
 * put a bare `@Json` on a `val` constructor parameter, and where Moshi's KSP codegen and
 * KotlinJsonAdapterFactory read it. Without it Kotlin 2.2+ warns that the default target will change
 * (KT-73255). Same reason for the `@param:` qualifiers on injected `private val`s elsewhere.
 */
@JsonClass(generateAdapter = true)
data class EventDto(
    @param:Json(name = "year") val year: Int? = null,
    @param:Json(name = "text") val text: String? = null,
    @param:Json(name = "pages") val pages: List<PageDto>? = null
)
