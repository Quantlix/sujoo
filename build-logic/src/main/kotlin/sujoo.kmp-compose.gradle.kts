import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// shared/client: shared Compose UI and state for the android and desktop (jvm) hosts.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("sujoo.ktlint")
}

kotlin {
    jvmToolchain(Sujoo.JDK)

    android {
        compileSdk = Sujoo.COMPILE_SDK
        minSdk = Sujoo.MIN_SDK
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    jvm()
}
