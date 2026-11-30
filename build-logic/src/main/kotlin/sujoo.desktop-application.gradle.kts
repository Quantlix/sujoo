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
            // The release workflow passes -Psujoo.version from the tag. MSI rejects a 0 major version.
            packageVersion = providers.gradleProperty("sujoo.version").getOrElse("1.0.0")
            windows {
                // Per user, so nothing runs elevated (toasts from an elevated process fail silently), with a Start menu entry.
                perUserInstall = true
                menu = true
                menuGroup = "Sujoo"
                // Never change: Windows matches it to upgrade an installed Sujoo in place instead of installing a second copy.
                upgradeUuid = "1162d40f-60fc-416e-ba2e-5b290d436ec8"
                iconFile.set(project.file("packaging/icon.ico"))
            }
        }
    }
}
