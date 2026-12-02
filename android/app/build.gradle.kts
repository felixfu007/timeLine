import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
}

// Release signing config, loaded from a local, gitignored `keystore.properties` (see
// android/.gitignore + the "release" skill for how it's generated). Deliberately tolerant of
// this file being absent — e.g. a fresh clone on someone else's machine, or CI without the
// secret — so `./gradlew assembleDebug` and plain compilation still work everywhere; only
// `assembleRelease` actually needs it, and produces an *unsigned* APK without it (Gradle's own
// behavior when no signingConfig is attached), which is a safe, obvious-when-you-try-to-install-it
// fallback rather than a hard build failure.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}
val hasReleaseSigningConfig = keystorePropertiesFile.exists()

// An unsigned .aab is never useful (Play rejects it), so unlike assembleRelease, bundleRelease
// fails fast when the signing config is missing instead of silently producing one.
gradle.taskGraph.whenReady {
    if (!hasReleaseSigningConfig && allTasks.any { it.name == "bundleRelease" }) {
        throw GradleException(
            "bundleRelease needs android/keystore.properties (storeFile, storePassword, " +
                "keyAlias, keyPassword) — see .claude/skills/release/SKILL.md"
        )
    }
}

// =================================================================================================
// AdMob IDs — THE ONE PLACE to put the real production IDs (AdMob console → Apps / Ad units).
// These are not secrets (they ship inside every APK and are meant to be committed). While any of
// them is still a REPLACE_WITH_REAL_ID placeholder, every release-packaging task (assembleRelease,
// bundleRelease, …) FAILS — see the task-graph check right below — so a placeholder can never
// reach Play by accident.
//
// Local R8/release verification before the real IDs exist: pass -PallowTestAdIdsInRelease=true,
// which makes the *release* variant use Google's official test IDs instead (test ads only, never
// earns revenue — an artifact built that way must NOT be uploaded to Play).
// Debug builds always use Google's test IDs, regardless of what's below — clicking/viewing real
// ads from your own debug builds is an AdMob policy violation ("invalid traffic").
// =================================================================================================
val admobReleaseAppId = "ca-app-pub-1488084326214338~4847721628"
val admobReleaseBannerUnitId = "ca-app-pub-1488084326214338/4624807456" // banner_main
val admobReleaseInterstitialUnitId = "ca-app-pub-1488084326214338/4619444733" // interstitial_detail_back

// Google's official, always-fill test IDs (https://developers.google.com/admob/android/test-ads).
val admobTestAppId = "ca-app-pub-3940256099942544~3347511713"
val admobTestBannerUnitId = "ca-app-pub-3940256099942544/9214589741" // adaptive banner
val admobTestInterstitialUnitId = "ca-app-pub-3940256099942544/1033173712"

val allowTestAdIdsInRelease = providers.gradleProperty("allowTestAdIdsInRelease").orNull == "true"
val releaseAdIdsArePlaceholders =
    listOf(admobReleaseAppId, admobReleaseBannerUnitId, admobReleaseInterstitialUnitId)
        .any { it.startsWith("REPLACE_WITH") }

gradle.taskGraph.whenReady {
    val releasePackagingTasks = setOf("assembleRelease", "bundleRelease", "packageRelease", "packageReleaseBundle")
    if (allTasks.none { it.project == project && it.name in releasePackagingTasks }) return@whenReady
    if (allowTestAdIdsInRelease) {
        logger.warn(
            "WARNING: -PallowTestAdIdsInRelease=true - this release build uses Google's TEST AdMob " +
                "IDs. For local R8 verification only; do NOT upload it to Google Play."
        )
    } else if (releaseAdIdsArePlaceholders) {
        throw GradleException(
            "Release AdMob IDs are still placeholders (REPLACE_WITH_REAL_ID) in " +
                "android/app/build.gradle.kts - fill in admobReleaseAppId / admobReleaseBannerUnitId / " +
                "admobReleaseInterstitialUnitId from the AdMob console, or pass " +
                "-PallowTestAdIdsInRelease=true for a local, NOT-for-upload verification build."
        )
    }
}

// Interstitial "no interstitials in the first 24 h after install" rule (ads/InterstitialFrequencyPolicy.kt)
// makes a freshly installed test build useless for interstitial QA for a whole day, and moving the
// device clock instead would also change "today's" events. QA-only override, in minutes:
//   ./gradlew assembleDebug -PinterstitialInstallGraceMinutes=0
//   ./gradlew assembleRelease -PallowTestAdIdsInRelease=true -PinterstitialInstallGraceMinutes=0
// Honored in debug, and in release ONLY together with -PallowTestAdIdsInRelease=true (a build that
// must never be uploaded anyway); any other release packaging with it set FAILS below, so a
// shortened grace can't reach Play.
val interstitialInstallGraceMinutesOverride: Long? =
    providers.gradleProperty("interstitialInstallGraceMinutes").orNull?.let {
        it.toLongOrNull()?.takeIf { minutes -> minutes >= 0 }
            ?: throw GradleException("-PinterstitialInstallGraceMinutes must be a non-negative integer, got '$it'")
    }
val defaultInterstitialInstallGraceMillis = 24L * 60 * 60 * 1000
fun interstitialInstallGraceMillisField(allowOverride: Boolean): String =
    "${if (allowOverride && interstitialInstallGraceMinutesOverride != null) interstitialInstallGraceMinutesOverride * 60_000L else defaultInterstitialInstallGraceMillis}L"

gradle.taskGraph.whenReady {
    val releasePackagingTasks = setOf("assembleRelease", "bundleRelease", "packageRelease", "packageReleaseBundle")
    if (allTasks.none { it.project == project && it.name in releasePackagingTasks }) return@whenReady
    if (interstitialInstallGraceMinutesOverride != null && !allowTestAdIdsInRelease) {
        throw GradleException(
            "-PinterstitialInstallGraceMinutes is for QA builds only: in release it requires " +
                "-PallowTestAdIdsInRelease=true (a NOT-for-upload build)."
        )
    }
}

// Optional UMP (consent) debug hook, debug builds only, OFF unless explicitly requested:
//   ./gradlew assembleDebug -PumpDebugGeography=EEA [-PumpTestDeviceHashedId=<id from logcat>]
// Values: EEA, REGULATED_US_STATE, OTHER (UMP deprecated NOT_EEA in favor of OTHER). Emulators are test devices automatically; a
// physical device needs its hashed id (UMP logs it on the first consent request). Release builds
// always get empty strings here, so the hook can't leak into production.
val umpDebugGeography = providers.gradleProperty("umpDebugGeography").orNull.orEmpty()
val umpTestDeviceHashedId = providers.gradleProperty("umpTestDeviceHashedId").orNull.orEmpty()

android {
    namespace = "com.timeline.onthisday"
    compileSdk = 36

    defaultConfig {
        // Google Play package name — permanently bound on first upload, never change it.
        // Deliberately differs from `namespace` (the Kotlin/R package, which can stay as-is):
        // the old "com.timeline" prefix is a domain we don't own, so the Play identity uses
        // the owner's GitHub Pages domain instead (decided 2026-12-01, docs/release.md).
        applicationId = "io.github.felixfu007.onthisday"
        // minSdk 26 chosen so java.time (LocalDate/Instant) can be used directly for
        // month/day/cache-timestamp handling without needing core library desugaring.
        minSdk = 26
        // Play requires new apps/updates to target API 36+ (answer/11926878, read 2026-12-01).
        targetSdk = 36
        versionCode = 5
        versionName = "0.10.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigningConfig) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 + resource shrinking on from the first Play release (cheapest time to turn
            // them on — see docs/google-play-publishing-playbook.md §4.3). Always cold-start
            // smoke test a *release* build after touching dependencies: R8-only crashes don't
            // show up in debug.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigningConfig) {
                signingConfig = signingConfigs.getByName("release")
            }

            // AdMob IDs — see the "AdMob IDs" block at the top of this file.
            val useTestIds = allowTestAdIdsInRelease
            manifestPlaceholders["admobAppId"] = if (useTestIds) admobTestAppId else admobReleaseAppId
            buildConfigField(
                "String", "ADMOB_BANNER_AD_UNIT_ID",
                "\"${if (useTestIds) admobTestBannerUnitId else admobReleaseBannerUnitId}\""
            )
            buildConfigField(
                "String", "ADMOB_INTERSTITIAL_AD_UNIT_ID",
                "\"${if (useTestIds) admobTestInterstitialUnitId else admobReleaseInterstitialUnitId}\""
            )
            buildConfigField("String", "UMP_DEBUG_GEOGRAPHY", "\"\"")
            buildConfigField("String", "UMP_TEST_DEVICE_HASHED_ID", "\"\"")
            buildConfigField(
                "long", "INTERSTITIAL_INSTALL_GRACE_MILLIS",
                interstitialInstallGraceMillisField(allowOverride = useTestIds)
            )
        }
        debug {
            isMinifyEnabled = false

            manifestPlaceholders["admobAppId"] = admobTestAppId
            buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"$admobTestBannerUnitId\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_AD_UNIT_ID", "\"$admobTestInterstitialUnitId\"")
            buildConfigField("String", "UMP_DEBUG_GEOGRAPHY", "\"$umpDebugGeography\"")
            buildConfigField("String", "UMP_TEST_DEVICE_HASHED_ID", "\"$umpTestDeviceHashedId\"")
            buildConfigField(
                "long", "INTERSTITIAL_INSTALL_GRACE_MILLIS",
                interstitialInstallGraceMillisField(allowOverride = true)
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // Required (AGP 8+ defaults this to false) because NetworkModule reads
        // BuildConfig.DEBUG / BuildConfig.VERSION_NAME for the OkHttp logging interceptor
        // and the Wikimedia-compliant User-Agent header. Also carries the per-build-type AdMob ad
        // unit IDs + UMP debug hook (ads/AdUnitIds.kt).
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Kotlin >= 2.2 turned the old `android { kotlinOptions { jvmTarget = "17" } }` DSL into a hard error;
// this is its replacement (same JVM 17 target as compileOptions above).
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // AndroidX / Compose
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // ProcessLifecycleOwner: interstitial "session" = one app foreground period
    // (ads/InterstitialFrequencyPolicy.kt). Already transitive; declared since we use it directly.
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Hilt (DI)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)

    // Room (local DB / cache)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Retrofit + Moshi + OkHttp (Wikipedia On This Day API client)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.moshi)
    implementation(libs.moshi.kotlin)
    ksp(libs.moshi.kotlin.codegen)
    implementation(libs.okhttp.core)
    // NOTE: implementation (not debugImplementation) — NetworkModule.kt references
    // HttpLoggingInterceptor from main source set code (gated at runtime by BuildConfig.DEBUG),
    // so the class must be on the compile classpath for the release variant too.
    implementation(libs.okhttp.logging.interceptor)

    // WorkManager (background scheduling — wired up in M4)
    implementation(libs.androidx.work.runtime.ktx)

    // Glance (Widget UI — wired up in M3)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    // DataStore (settings persistence — wired up in M6)
    implementation(libs.androidx.datastore.preferences)

    // AppCompat (per-app language override, F-07 — wired up in M6)
    implementation(libs.androidx.appcompat)

    // Google AdMob (banner + interstitial) + UMP consent — see the ads/ package and the
    // "AdMob IDs" block at the top of this file. App screens only; the Glance widget never
    // shows ads (RemoteViews can't host an AdView anyway).
    implementation(libs.play.services.ads)
    implementation(libs.user.messaging.platform)

    // Coroutines
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    // Test
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
