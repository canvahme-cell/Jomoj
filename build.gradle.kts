plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

// Shared values read by the Groovy engine modules via rootProject.ext
extra["compileSdk"] = 35
extra["minSdk"] = 29          // Android 10
extra["targetSdk"] = 30       // see docs/PLAN.md "Why targetSdk 30"
extra["ndkVersion"] = "27.2.12479018"
extra["abis"] = listOf("arm64-v8a", "x86_64")
