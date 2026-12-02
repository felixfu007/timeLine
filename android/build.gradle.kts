// Top-level build file: declares plugin versions used by sub-modules but does not apply them here.
// See android/gradle/libs.versions.toml for the actual version numbers (version catalog).

// Newer R8 than the one AGP 8.10.1 bundles, so release shrinking understands Kotlin 2.3 metadata
// (the "r8" note in libs.versions.toml). Must come before plugins {} so AGP picks it up.
buildscript {
    repositories {
        google()
    }
    dependencies {
        classpath(libs.android.tools.r8)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt.android) apply false
}
