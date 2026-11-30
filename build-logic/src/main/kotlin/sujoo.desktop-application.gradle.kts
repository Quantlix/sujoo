import org.jetbrains.compose.desktop.application.dsl.TargetFormat

// apps/desktop: Compose Desktop host on the JVM; MSI is the MVP installer.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("sujoo.ktlint")
}

kotlin {
    jvmToolchain(Sujoo.JDK)
    jvm()
}

compose.desktop {
    application {
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "Sujoo"
            vendor = "Quantlix"
            // MSI rejects a 0 major version; real versioning comes with releases.
            packageVersion = "1.0.0"
            windows {
                // Per user, so nothing runs elevated (toasts from an elevated process fail silently), with a Start menu entry.
                perUserInstall = true
                menu = true
                menuGroup = "Sujoo"
            }
        }
    }
}
