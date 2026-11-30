// apps/android: thin Android host. AGP 9 compiles Kotlin itself, so no kotlin-android plugin.
plugins {
    id("com.android.application")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("sujoo.ktlint")
}

kotlin {
    jvmToolchain(Sujoo.JDK)
}

android {
    compileSdk = Sujoo.COMPILE_SDK
    defaultConfig {
        minSdk = Sujoo.MIN_SDK
        targetSdk = Sujoo.TARGET_SDK
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
