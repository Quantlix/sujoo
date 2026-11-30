plugins {
    id("sujoo.kmp-compose")
}

kotlin {
    android { namespace = "com.quantlix.sujoo.client" }

    sourceSets {
        commonMain.dependencies {
            // api: the screens and the Reminders orchestrator hand core types (View, Row, Settings) to the hosts.
            api(project(":shared:core"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
