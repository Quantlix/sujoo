import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// shared/core: pure KMP library on android, jvm and js. iOS joins in v1.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("sujoo.ktlint")
}

kotlin {
    jvmToolchain(Sujoo.JDK)

    android {
        compileSdk = Sujoo.COMPILE_SDK
        minSdk = Sujoo.MIN_SDK
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        // Every target, android included, runs the same commonTest fixtures.
        withHostTest {}
    }
    jvm()
    js {
        nodejs()
        binaries.library()
        generateTypeScriptDefinitions()
        useEsModules()
    }
}
