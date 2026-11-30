plugins {
    id("sujoo.android-application")
}

android {
    namespace = "com.quantlix.sujoo.android"
    defaultConfig {
        // Permanent once uploaded to Play; confirm it before the first upload.
        applicationId = "com.quantlix.sujoo"
        versionCode = 1
        versionName = "0.0.0"
    }
}

dependencies {
    implementation(project(":shared:client"))
    implementation(libs.androidx.activity.compose)
}
