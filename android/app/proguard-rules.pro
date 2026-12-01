# R8 rules for release builds (minify + resource shrinking enabled since the first Play release).
#
# Retrofit, OkHttp, Moshi (incl. codegen adapters), Room, Hilt, WorkManager and Glance all ship
# their own consumer rules inside their AARs/JARs, so only app-specific reflection needs to be
# covered here.

# Wikipedia API DTOs: parsed by Moshi's @JsonClass codegen adapters, but NetworkModule also
# registers KotlinJsonAdapterFactory (reflection) as a fallback, which needs the original
# property names and Kotlin metadata. The package holds a handful of small DTOs only.
-keep class com.timeline.onthisday.data.remote.dto.** { *; }
-keep class kotlin.Metadata { *; }
