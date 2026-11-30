plugins {
    id("sujoo.desktop-application")
}

kotlin {
    sourceSets {
        jvmMain.dependencies {
            implementation(project(":shared:client"))
            implementation(compose.desktop.currentOs)
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
    }
}

compose.desktop.application.mainClass = "com.quantlix.sujoo.desktop.MainKt"
