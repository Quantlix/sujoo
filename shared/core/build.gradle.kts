plugins {
    id("sujoo.kmp-library")
}

kotlin {
    android { namespace = "com.quantlix.sujoo.core" }
    // npm package name that apps/site and apps/extension import; its final shape is not settled yet.
    js { outputModuleName = "sujoo-core" }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
