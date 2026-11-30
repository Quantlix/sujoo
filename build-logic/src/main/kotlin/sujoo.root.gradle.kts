import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootPlugin
import org.jetbrains.kotlin.gradle.targets.js.npm.NpmExtension

// Root project only: its outputs (Kotlin/JS npm workspace, WiX download, reports) go under .gradle/, not a root build/.
layout.buildDirectory.set(layout.projectDirectory.dir(".gradle/build"))

// Keep Kotlin/JS's npm lockfile under gradle/ instead of a root kotlin-js-store/.
plugins.withType<NodeJsRootPlugin> {
    the<NpmExtension>().lockFileDirectory.set(layout.projectDirectory.dir("gradle/kotlin-js-store"))
}
